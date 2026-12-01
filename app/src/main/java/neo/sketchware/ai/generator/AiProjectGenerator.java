package neo.sketchware.ai.generator;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import neo.sketchware.ai.api.AiClient;
import neo.sketchware.ai.api.AiClientFactory;
import neo.sketchware.ai.api.AiException;
import neo.sketchware.ai.api.AiMessage;
import neo.sketchware.ai.config.AiConfiguration;

/**
 * Generates a whole Sketchware project from a description: asks the model, turns its answer into
 * a project, and lets the model correct itself when the answer can't be used.
 * <p>
 * {@link #generate(String, ProgressListener)} blocks for as long as the model takes, so run it on
 * a background thread.
 */
public class AiProjectGenerator {

    /**
     * How many times the model gets to correct an unusable answer before giving up.
     */
    private static final int MAX_REPAIR_ATTEMPTS = 3;

    private final AiClient client;
    private final AiResponseParser parser = new AiResponseParser();
    private final AiProjectBuilder builder;
    private final AiProjectReader reader;
    private final Gson gson = new Gson();

    public AiProjectGenerator(@NonNull Context context, @NonNull AiConfiguration configuration) {
        this(context, AiClientFactory.create(configuration));
    }

    /** Creates a generator with a caller-supplied provider adapter (Neo's saved agent store). */
    public AiProjectGenerator(@NonNull Context context, @NonNull AiClient client) {
        this.client = client;
        builder = new AiProjectBuilder(context);
        reader = new AiProjectReader(context);
    }

    /**
     * @param description What the user wants, in their own words.
     * @return The created project.
     * @throws AiException     If the provider couldn't be reached or refused the request.
     * @throws AiSpecException If the model kept answering with something that can't be built.
     */
    @NonNull
    public Result generate(@NonNull String description, @NonNull ProgressListener listener) throws AiException, AiSpecException {
        return run(description, null, List.of(), listener, stageForPrompt(description, false));
    }

    /**
     * Changes an existing project as described. The project is backed up first, see
     * {@link AiProjectBackup}.
     *
     * @param request What to change, in the user's own words.
     * @return The changed project.
     * @throws AiException     If the provider couldn't be reached or refused the request.
     * @throws AiSpecException If the project can't be read, or the model kept answering with
     *                         something that can't be built. The project is unchanged then.
     */
    @NonNull
    public Result edit(@NonNull String sc_id, @NonNull String request, @NonNull ProgressListener listener) throws AiException, AiSpecException {
        listener.onProgress(Stage.READING);
        AiProjectReader.Result current = reader.read(sc_id);
        return run(AiProjectPrompt.edit(gson.toJson(current.getSpec()), request), sc_id, current.getUnsupported(),
                listener, stageForPrompt(request, true));
    }

    /**
     * @param sc_id The project to update, or null to create a new one.
     */
    private Result run(String firstMessage, String sc_id, List<String> unsupported, ProgressListener listener,
                       Stage taskStage) throws AiException, AiSpecException {
        List<AiMessage> conversation = new ArrayList<>();
        conversation.add(AiMessage.user(firstMessage));

        AiSpecException lastProblem = null;
        int transportRetries = 0;
        for (int attempt = 0; attempt <= MAX_REPAIR_ATTEMPTS; attempt++) {
            listener.onProgress(taskStage);
            String answer;
            try {
                answer = client.complete(AiProjectPrompt.system(), conversation);
            } catch (AiException e) {
                if (transportRetries < 1 && isTransientProviderFailure(e)) {
                    transportRetries++;
                    try {
                        Thread.sleep(1500L);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AiException("The AI generation was interrupted while retrying.", interrupted);
                    }
                    attempt--;
                    continue;
                }
                throw e;
            }

            try {
                listener.onProgress(Stage.BUILDING);
                AiProjectSpec spec = parser.parse(answer);
                if (spec.isReply()) {
                    return Result.reply(spec.reply.trim());
                }
                if (sc_id == null) {
                    return new Result(builder.build(spec), false, spec, AiProjectFiles.describe(spec), unsupported);
                }
                builder.update(sc_id, spec);
                return new Result(sc_id, true, spec, AiProjectFiles.describe(spec), unsupported);
            } catch (AiSpecException e) {
                lastProblem = e;
                // Do not resend a potentially huge malformed/truncated answer. The original
                // request remains in the conversation, and the repair prompt carries the issue.
                conversation.add(AiMessage.assistant("The previous generated response could not be accepted. I will regenerate the complete project."));
                conversation.add(AiMessage.user(AiProjectPrompt.repair(e.getMessage())));
            }
        }
        throw lastProblem;
    }

    private static boolean isTransientProviderFailure(AiException error) {
        String message = error == null ? "" : String.valueOf(error.getMessage()).toLowerCase(Locale.ROOT);
        int status = error == null ? AiException.NO_STATUS : error.getStatusCode();
        return status == 408 || status == 429 || status >= 500
                || message.contains("timed out") || message.contains("timeout")
                || message.contains("reached its token limit") || message.contains("output token limit")
                || message.contains("may be incomplete") || message.contains("http 429")
                || message.contains("http 500") || message.contains("http 502")
                || message.contains("http 503") || message.contains("http 504")
                || message.contains("temporarily unavailable") || message.contains("connection reset")
                || message.contains("connection refused") || message.contains("connection abort")
                || message.contains("connection was interrupted")
                || message.contains("software caused connection abort") || message.contains("broken pipe")
                || message.contains("could not connect") || message.contains("server is still loading");
    }

    public enum Stage {
        /**
         * Reading the project that is to be changed.
         */
        READING,
        /**
         * Waiting for the model's first answer.
         */
        GENERATING,
        /**
         * The last answer was unusable, waiting for a corrected one.
         */
        REPAIRING,
        /** The user asked to repair or correct existing behaviour. */
        FIXING,
        /** The user asked for layout, styling or visual changes. */
        DESIGNING,
        /** The user asked to add or implement functionality. */
        IMPLEMENTING,
        /** The user asked to optimize performance or resource use. */
        OPTIMIZING,
        /** The user asked for analysis or review. */
        ANALYZING,
        /** The user asked for a general change to an existing project. */
        UPDATING,
        /**
         * Turning the answer into a project.
         */
        BUILDING
    }

    /** Selects a progress label from the actual requested task instead of showing a generic repair label. */
    @NonNull
    public static Stage stageForPrompt(@NonNull String prompt, boolean existingProject) {
        String value = prompt.toLowerCase(Locale.ROOT);
        if (containsAny(value, "fix", "fixing", "bug", "bugs", "error", "errors", "issue", "issues", "repair", "correct", "resolve", "crash", "problem", "not working", "theek", "sahi", "dikkat", "kharab")) return Stage.FIXING;
        if (containsAny(value, "design", "designing", "redesign", "layout", "ui", "ux", "theme", "colour", "color", "visual", "appearance", "style", "sundar", "badal design")) return Stage.DESIGNING;
        if (containsAny(value, "optimize", "optimise", "optimizing", "optimising", "performance", "faster", "slow", "memory usage", "fast", "tez")) return Stage.OPTIMIZING;
        if (containsAny(value, "analyze", "analyse", "analyzing", "analysing", "review", "inspect", "explain", "audit")) return Stage.ANALYZING;
        if (containsAny(value, "implement", "implementing", "add", "adding", "create", "creating", "build", "building", "develop", "integrate", "feature", "functionality", "make", "banao", "banana", "jodo", "lagao")) return Stage.IMPLEMENTING;
        return existingProject ? Stage.UPDATING : Stage.GENERATING;
    }

    private static boolean containsAny(String value, String... terms) {
        String normalized = " " + value.replaceAll("[^a-z0-9]+", " ").trim() + " ";
        for (String term : terms) {
            String normalizedTerm = " " + term.replaceAll("[^a-z0-9]+", " ").trim() + " ";
            if (normalized.contains(normalizedTerm)) return true;
        }
        return false;
    }

    /**
     * Called on the thread {@link #generate(String, ProgressListener)} runs on.
     */
    public interface ProgressListener {
        void onProgress(@NonNull Stage stage);
    }

    public static final class Result {
        private final String sc_id;
        private final boolean updated;
        private final AiProjectSpec spec;
        private final List<GeneratedFile> files;
        private final List<String> notCarriedOver;
        private final String reply;

        private Result(String sc_id, boolean updated, AiProjectSpec spec, List<GeneratedFile> files, List<String> notCarriedOver) {
            this(sc_id, updated, spec, files, notCarriedOver, null);
        }

        private Result(String sc_id, boolean updated, AiProjectSpec spec, List<GeneratedFile> files,
                       List<String> notCarriedOver, String reply) {
            this.sc_id = sc_id;
            this.updated = updated;
            this.spec = spec;
            this.files = files;
            this.notCarriedOver = notCarriedOver;
            this.reply = reply;
        }

        private static Result reply(String reply) {
            return new Result("", false, new AiProjectSpec(), List.of(), List.of(), reply);
        }

        /**
         * @return Whether the model answered in words, without creating or changing a project.
         */
        public boolean isReply() {
            return reply != null;
        }

        /**
         * @return The model's answer, for {@link #isReply()} results.
         */
        @NonNull
        public String getReply() {
            return reply == null ? "" : reply;
        }

        /**
         * @return Whether an existing project was changed, rather than a new one created.
         */
        public boolean isUpdate() {
            return updated;
        }

        /**
         * @return For updates: what the old project had that the AI couldn't keep.
         */
        @NonNull
        public List<String> getNotCarriedOver() {
            return notCarriedOver;
        }

        @NonNull
        public List<GeneratedFile> getFiles() {
            return files;
        }

        @NonNull
        public String getScId() {
            return sc_id;
        }

        @NonNull
        public AiProjectSpec getSpec() {
            return spec;
        }
    }
}
