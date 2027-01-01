package mod.sketchlibx.project.git;

import org.eclipse.jgit.api.RmCommand;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.WorkingTreeIterator;
import java.nio.file.StandardCopyOption;
import pro.sketchware.utility.FilePathUtil;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.badge.BadgeDrawable;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.ListBranchCommand;
import org.eclipse.jgit.api.MergeResult;
import org.eclipse.jgit.api.PullResult;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.util.io.DisabledOutputStream;
import org.eclipse.jgit.diff.RawTextComparator;
import org.eclipse.jgit.dircache.DirCacheIterator;
import org.eclipse.jgit.lib.BranchTrackingStatus;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.FetchResult;
import org.eclipse.jgit.transport.PushResult;
import org.eclipse.jgit.transport.RemoteConfig;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.TagOpt;
import org.eclipse.jgit.transport.URIish;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.FileTreeIterator;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.filter.PathFilter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import a.a.a.ProjectBuilder;
import a.a.a.eC;
import a.a.a.hC;
import a.a.a.iC;
import a.a.a.jC;
import a.a.a.kC;
import a.a.a.lC;
import a.a.a.wq;
import a.a.a.xq;
import a.a.a.yq;
import pro.sketchware.R;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class GitClientBottomSheet extends BottomSheetDialogFragment {

    private String sc_id;
    private ViewPager viewPager;
    private TabLayout tabLayout;
    
    private final int[] tabIcons = { R.drawable.ic_mtrl_article, R.drawable.ic_mtrl_history, R.drawable.ic_mtrl_branches, R.drawable.ic_mtrl_cloud, R.drawable.ic_mtrl_settings };
    private final String[] tabTitles = {"Changes", "History", "Branches", "Remotes", "Settings"};

    private Git git;
    private File repoDir;
    private View rootView;
    private View changesTabView;
    private View historyTabView;

    private ChangesAdapter changesAdapter;
    private HistoryAdapter historyAdapter;
    private GitBranchAdapter branchAdapter;
    private GitRemoteAdapter remoteAdapter;

    private List<ChangesAdapter.GitFile> lastChangeList = new ArrayList<>();
    private List<RevCommit> lastCommitList = new ArrayList<>();
    private List<Ref> lastBranchList = new ArrayList<>();
    private List<RemoteConfig> lastRemoteList = new ArrayList<>();
    private RepoStatusSummary lastStatusSummary = new RepoStatusSummary();

    private AlertDialog progressDialog;
    private BottomSheetBehavior<FrameLayout> sheetBehavior;
    private boolean sheetExpanded;

    private final ExecutorService gitExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public GitClientBottomSheet(String sc_id) {
        this.sc_id = sc_id;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String repoPath = FileUtil.getExternalStorageDir() + "/.sketchware/data/" + sc_id + "/git_workspace";
        repoDir = new File(repoPath);
        try {
            if (new File(repoDir, ".git").exists()) {
                git = Git.open(repoDir);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT;
                bottomSheet.setLayoutParams(layoutParams);

                sheetBehavior = BottomSheetBehavior.from(bottomSheet);
                sheetBehavior.setFitToContents(false);
                sheetBehavior.setHalfExpandedRatio(0.68f);
                sheetBehavior.setSkipCollapsed(false);
                sheetBehavior.setHideable(false);
                sheetBehavior.setDraggableOnNestedScroll(false);
                sheetBehavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
                sheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
                    @Override
                    public void onStateChanged(@NonNull View bottomSheetView, int newState) {
                        if (newState == BottomSheetBehavior.STATE_COLLAPSED && isAdded()) {
                            sheetBehavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
                            return;
                        }
                        sheetExpanded = newState == BottomSheetBehavior.STATE_EXPANDED;
                        updateSheetExpandButton();
                    }

                    @Override
                    public void onSlide(@NonNull View bottomSheetView, float slideOffset) {
                    }
                });
            }
        });
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_git_client, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        rootView = view;

        TextView tvRepoName = view.findViewById(R.id.tv_hero_title);
        if (tvRepoName != null) tvRepoName.setText("Project: " + sc_id);

        viewPager = view.findViewById(R.id.view_pager);
        tabLayout = view.findViewById(R.id.tab_layout);
        viewPager.setAdapter(new GitPagerAdapter(requireContext()));
        androidx.core.view.ViewCompat.setNestedScrollingEnabled(viewPager, true);
        viewPager.setOffscreenPageLimit(Math.max(1, tabTitles.length - 1));
        tabLayout.setupWithViewPager(viewPager);

        for (int i = 0; i < tabLayout.getTabCount(); i++) {
            TabLayout.Tab tab = tabLayout.getTabAt(i);
            if (tab != null) {
                tab.setIcon(tabIcons[i]);
                tab.setText(tabTitles[i]);
            }
        }

        view.findViewById(R.id.btn_action_refresh).setOnClickListener(v -> refreshSourceThenAll());
        view.findViewById(R.id.btn_action_info).setOnClickListener(v -> showProjectInfoDialog());

        View btnSettings = view.findViewById(R.id.btn_hero_settings);
        if (btnSettings != null) btnSettings.setOnClickListener(v -> viewPager.setCurrentItem(4, true));

        View btnExpand = view.findViewById(R.id.btn_expand_sheet);
        if (btnExpand != null) {
            btnExpand.setOnClickListener(v -> {
                if (sheetBehavior == null) return;
                sheetExpanded = !sheetExpanded;
                sheetBehavior.setState(sheetExpanded
                        ? BottomSheetBehavior.STATE_EXPANDED
                        : BottomSheetBehavior.STATE_HALF_EXPANDED);
                updateSheetExpandButton();
            });
            updateSheetExpandButton();
        }

        View branchPicker = view.findViewById(R.id.btn_switch_branch);
        if (branchPicker != null) branchPicker.setOnClickListener(v -> showBranchPicker());
        View branchLabel = view.findViewById(R.id.tv_hero_branch);
        if (branchLabel != null) branchLabel.setOnClickListener(v -> showBranchPicker());

        if (git == null) {
            SketchwareUtil.toastError("Git repository not found for this project.");
        } else {
            refreshAll();
            checkAutoFetch();
        }
    }

    private void updateSheetExpandButton() {
        if (rootView == null) return;
        View expandButton = rootView.findViewById(R.id.btn_expand_sheet);
        if (expandButton instanceof android.widget.ImageButton) {
            ((android.widget.ImageButton) expandButton).setImageResource(
                    sheetExpanded ? R.drawable.ic_mtrl_fullscreen_exit : R.drawable.ic_mtrl_fullscreen);
            expandButton.setContentDescription(sheetExpanded ? "Restore sheet size" : "Expand to full screen");
        }
    }

    private void showBranchPicker() {
        if (!isAdded() || lastBranchList.isEmpty()) {
            SketchwareUtil.toast("No branches found");
            return;
        }
        List<Ref> branches = new ArrayList<>(lastBranchList);
        String[] labels = new String[branches.size()];
        int checked = -1;
        String current = lastStatusSummary.currentBranch;
        for (int i = 0; i < branches.size(); i++) {
            Ref branch = branches.get(i);
            String fullName = branch.getName();
            labels[i] = fullName.replace("refs/heads/", "").replace("refs/remotes/", "");
            if (fullName.equals(Constants.R_HEADS + current)
                    || labels[i].equals(current)) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Switch branch")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    Ref selected = branches.get(which);
                    dialog.dismiss();
                    if (!selected.getName().equals(Constants.R_HEADS + current)) checkoutBranch(selected);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void checkAutoFetch() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);
        if (prefs.getBoolean("auto_fetch", false)) {
            doFetch(false); 
        }
    }

    private long getFileSizeBytes(File file) {
        if (file == null || !file.exists()) return 0;
        if (!file.isDirectory()) return file.length();
        long size = 0;
        File[] files = file.listFiles();
        if (files != null) {
            for (File f : files) size += getFileSizeBytes(f);
        }
        return size;
    }

    private void showProjectInfoDialog() {
        runGitTask("Calculating...", true, () -> {
            long size = getFileSizeBytes(repoDir);
            int commits = 0;
            try {
                if (git.getRepository().resolve(Constants.HEAD) != null) {
                    for (RevCommit ignored : git.log().call()) commits++;
                }
            } catch(Exception ignored){}
            int branches = git.branchList().setListMode(ListBranchCommand.ListMode.ALL).call().size();
            return new long[]{size, commits, branches};
        }, new GitTaskCallback<long[]>() {
            @Override public void onSuccess(long[] data) {
                String sizeStr = new DecimalFormat("#,##0.#").format(data[0] / 1024.0 / 1024.0) + " MB";
                String msg = "Repository Size: " + sizeStr + "\n" +
                             "Total Commits: " + data[1] + "\n" +
                             "Total Branches: " + data[2];
                new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Project Info")
                    .setMessage(msg)
                    .setPositiveButton("Close", null)
                    .show();
            }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        });
    }

    private CredentialsProvider getCredentials() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);
        String token = prefs.getString("token", "");
        String username = prefs.getString("git_username", prefs.getString("name", ""));
        return new UsernamePasswordCredentialsProvider(username, token);
    }

    private void showProgressDialog(String message) {
        mainHandler.post(() -> {
            if (!isAdded()) return;
            if (progressDialog == null) {
                LinearLayout container = new LinearLayout(requireContext());
                container.setGravity(Gravity.CENTER_VERTICAL);
                container.setOrientation(LinearLayout.HORIZONTAL);
                int padding = SketchwareUtil.dpToPx(24);
                container.setPadding(padding, padding, padding, padding);

                ProgressBar progressBar = new ProgressBar(requireContext());
                container.addView(progressBar);

                TextView tvMessage = new TextView(requireContext());
                tvMessage.setId(android.R.id.message);
                tvMessage.setText(message);
                tvMessage.setTextColor(ThemeUtils.getColor(requireContext(), R.attr.colorOnSurface));
                tvMessage.setTextSize(16f);
                tvMessage.setPadding(SketchwareUtil.dpToPx(16), 0, 0, 0);
                container.addView(tvMessage);

                progressDialog = new MaterialAlertDialogBuilder(requireContext())
                        .setView(container)
                        .setCancelable(false)
                        .create();
            } else {
                TextView msgView = progressDialog.findViewById(android.R.id.message);
                if (msgView != null) msgView.setText(message);
            }
            if (!progressDialog.isShowing()) progressDialog.show();
        });
    }

    private void hideProgressDialog() {
        mainHandler.post(() -> {
            if (progressDialog != null && progressDialog.isShowing()) {
                progressDialog.dismiss();
            }
        });
    }

    private interface GitTask<T> { T run() throws Exception; }
    private interface GitTaskCallback<T> { void onSuccess(T result); void onError(String message); }

    private <T> void runGitTask(@Nullable String progressMessage, boolean showProgress, GitTask<T> task, GitTaskCallback<T> callback) {
        if (git == null) {
            SketchwareUtil.toastError("Git repository not initialized.");
            return;
        }
        if (showProgress && progressMessage != null) showProgressDialog(progressMessage);
        gitExecutor.execute(() -> {
            try {
                T result = task.run();
                mainHandler.post(() -> {
                    if (showProgress) hideProgressDialog();
                    if (isAdded()) callback.onSuccess(result);
                });
            } catch (Exception e) {
                e.printStackTrace();
                String friendly = GitErrorMapper.map(e);
                mainHandler.post(() -> {
                    if (showProgress) hideProgressDialog();
                    if (isAdded()) callback.onError(friendly);
                });
            }
        });
    }

    private static final class RepoStatusSummary {
        int stagedCount, unstagedCount, untrackedCount, conflictCount, ahead, behind;
        String currentBranch = "";
    }

    private static final class RawStatusData {
        final Set<String> modified = new HashSet<>();
        final Set<String> changed = new HashSet<>();
        final Set<String> added = new HashSet<>();
        final Set<String> removed = new HashSet<>();
        final Set<String> missing = new HashSet<>();
        final Set<String> untracked = new HashSet<>();
        final Set<String> conflicting = new HashSet<>();
        final Map<String, String> stagedRenames = new LinkedHashMap<>();
        final Map<String, String> unstagedRenames = new LinkedHashMap<>();
        String currentBranch = "";
        int ahead, behind;
    }

    private void collectRenames(Repository repo, boolean staged, Map<String, String> outNewToOld) {
        try (ObjectReader reader = repo.newObjectReader()) {
            AbstractTreeIterator oldIter;
            AbstractTreeIterator newIter;
            if (staged) {
                ObjectId headTree = repo.resolve("HEAD^{tree}");
                if (headTree == null) return; 
                CanonicalTreeParser headIter = new CanonicalTreeParser();
                headIter.reset(reader, headTree);
                oldIter = headIter;
                newIter = new DirCacheIterator(repo.readDirCache());
            } else {
                oldIter = new DirCacheIterator(repo.readDirCache());
                newIter = new FileTreeIterator(repo);
            }
            try (DiffFormatter df = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
                df.setRepository(repo);
                df.setDiffComparator(RawTextComparator.DEFAULT);
                df.setDetectRenames(true);
                List<DiffEntry> entries = df.scan(oldIter, newIter);
                for (DiffEntry entry : entries) {
                    if (entry.getChangeType() == DiffEntry.ChangeType.RENAME) {
                        outNewToOld.put(entry.getNewPath(), entry.getOldPath());
                    }
                }
            }
        } catch (IOException ignored) {}
    }

    private void stageAll() throws Exception {
        git.add().addFilepattern(".").call();
        git.add().setUpdate(true).addFilepattern(".").call();
    }

    private void applyGitIgnore() throws Exception {
        List<String> ignored = new ArrayList<>();
        try (TreeWalk walk = new TreeWalk(git.getRepository())) {
            walk.addTree(new DirCacheIterator(git.getRepository().readDirCache()));
            walk.addTree(new FileTreeIterator(git.getRepository()));
            walk.setRecursive(false);
            Set<String> ignoredFolders = new HashSet<>();
            while (walk.next()) {
                String path = walk.getPathString();
                WorkingTreeIterator working = walk.getTree(1, WorkingTreeIterator.class);
                boolean insideIgnored = false;
                for (String folder : ignoredFolders) {
                    if (path.startsWith(folder)) {
                        insideIgnored = true;
                        break;
                    }
                }
                boolean isIgnored = insideIgnored || (working != null && working.isEntryIgnored());
                if (walk.isSubtree()) {
                    if (isIgnored) ignoredFolders.add(path + "/");
                    walk.enterSubtree();
                } else if (isIgnored && walk.getTree(0, DirCacheIterator.class) != null) {
                    ignored.add(path);
                }
            }
        }
        if (ignored.isEmpty()) return;
        RmCommand remove = git.rm().setCached(true);
        for (String path : ignored) remove.addFilepattern(path);
        remove.call();
    }

    private RawStatusData computeRawStatus() throws Exception {
        applyGitIgnore();
        Status status = git.status().call();
        Repository repo = git.getRepository();

        RawStatusData data = new RawStatusData();
        data.modified.addAll(status.getModified());
        data.changed.addAll(status.getChanged());
        data.added.addAll(status.getAdded());
        data.removed.addAll(status.getRemoved());
        data.missing.addAll(status.getMissing());
        data.untracked.addAll(status.getUntracked());
        data.conflicting.addAll(status.getConflicting());

        collectRenames(repo, true, data.stagedRenames);
        collectRenames(repo, false, data.unstagedRenames);

        for (Map.Entry<String, String> e : data.stagedRenames.entrySet()) {
            data.added.remove(e.getKey());
            data.removed.remove(e.getValue());
        }
        for (Map.Entry<String, String> e : data.unstagedRenames.entrySet()) {
            data.untracked.remove(e.getKey());
            data.missing.remove(e.getValue());
        }

        data.currentBranch = repo.getBranch();
        try {
            BranchTrackingStatus bts = BranchTrackingStatus.of(repo, data.currentBranch);
            if (bts != null) {
                data.ahead = bts.getAheadCount();
                data.behind = bts.getBehindCount();
            }
        } catch (Exception ignored) {}

        return data;
    }

    private void applyStatus(RawStatusData data) {
        if (!isAdded()) return;

        List<ChangesAdapter.GitFile> files = new ArrayList<>();
        for (String p : data.conflicting) files.add(new ChangesAdapter.GitFile(p, "Conflict", true));
        for (Map.Entry<String, String> e : data.stagedRenames.entrySet())
            files.add(ChangesAdapter.GitFile.renamed(e.getValue(), e.getKey(), true));
        for (Map.Entry<String, String> e : data.unstagedRenames.entrySet())
            files.add(ChangesAdapter.GitFile.renamed(e.getValue(), e.getKey(), false));
        for (String p : data.modified) files.add(new ChangesAdapter.GitFile(p, "Modified", false));
        for (String p : data.changed) files.add(new ChangesAdapter.GitFile(p, "Modified", true));
        for (String p : data.added) files.add(new ChangesAdapter.GitFile(p, "Added", true));
        for (String p : data.untracked) files.add(new ChangesAdapter.GitFile(p, "Untracked", false));
        for (String p : data.removed) files.add(new ChangesAdapter.GitFile(p, "Deleted", true));
        for (String p : data.missing) files.add(new ChangesAdapter.GitFile(p, "Deleted", false));

        lastChangeList = files;
        if (changesAdapter != null) changesAdapter.updateData(files);
        
        if (changesTabView != null) {
            boolean empty = files.isEmpty();
            View rv = changesTabView.findViewById(R.id.rv_changes);
            View emptyView = changesTabView.findViewById(R.id.layout_empty_changes);
            if (rv != null) rv.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (emptyView != null) emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        }

        RepoStatusSummary summary = new RepoStatusSummary();
        summary.stagedCount = data.changed.size() + data.added.size() + data.removed.size() + data.stagedRenames.size();
        summary.unstagedCount = data.modified.size() + data.missing.size() + data.unstagedRenames.size();
        summary.untrackedCount = data.untracked.size();
        summary.conflictCount = data.conflicting.size();
        summary.ahead = data.ahead;
        summary.behind = data.behind;
        summary.currentBranch = data.currentBranch;
        lastStatusSummary = summary;

        int totalChanges = summary.stagedCount + summary.unstagedCount + summary.untrackedCount + summary.conflictCount;
        TabLayout.Tab tab = tabLayout.getTabAt(0);
        if (tab != null) {
            BadgeDrawable badge = tab.getOrCreateBadge();
            if (totalChanges > 0) { badge.setVisible(true); badge.setNumber(totalChanges); }
            else { badge.setVisible(false); }
        }

        if (rootView != null) {
            TextView tvStatus = rootView.findViewById(R.id.tv_repo_status);
            if (tvStatus != null) tvStatus.setText(buildStatusText(summary));
            TextView tvBranch = rootView.findViewById(R.id.tv_hero_branch);
            if (tvBranch != null && data.currentBranch != null) tvBranch.setText(data.currentBranch);
            
            View commitBranchView = rootView.findViewById(R.id.tv_commit_branch);
            if (commitBranchView instanceof TextView && data.currentBranch != null) {
                ((TextView) commitBranchView).setText(data.currentBranch);
            }
        }
    }

    private String buildStatusText(RepoStatusSummary s) {
        StringBuilder sb = new StringBuilder();
        if (s.conflictCount > 0) {
            sb.append("\u26A0 ").append(s.conflictCount).append(s.conflictCount == 1 ? " Conflict" : " Conflicts");
            appendAheadBehind(sb, s);
            return sb.toString();
        }
        List<String> parts = new ArrayList<>();
        if (s.stagedCount > 0) parts.add(s.stagedCount + " Staged");
        if (s.untrackedCount > 0) parts.add(s.untrackedCount + " Untracked");
        if (s.unstagedCount > 0) parts.add(s.unstagedCount + " Modified");
        sb.append(parts.isEmpty() ? "Clean" : String.join(" • ", parts));
        appendAheadBehind(sb, s);
        return sb.toString();
    }

    private void appendAheadBehind(StringBuilder sb, RepoStatusSummary s) {
        if (s.ahead > 0 || s.behind > 0) {
            sb.append("  ");
            if (s.ahead > 0) sb.append("\u2191").append(s.ahead).append(' ');
            if (s.behind > 0) sb.append("\u2193").append(s.behind);
        }
    }

    private void refreshGitStatus() {
        runGitTask(null, false, this::computeRawStatus, new GitTaskCallback<RawStatusData>() {
            @Override public void onSuccess(RawStatusData data) { applyStatus(data); }
            @Override public void onError(String message) { SketchwareUtil.toastError("Failed to read status: " + message); }
        });
    }

    private List<RevCommit> computeCommitLog() throws Exception {
        List<RevCommit> list = new ArrayList<>();
        try {
            if (git.getRepository().resolve(Constants.HEAD) != null) {
                for (RevCommit c : git.log().call()) list.add(c);
            }
        } catch (Exception ignored) {}
        return list;
    }

    private void applyHistory(List<RevCommit> commits) {
        lastCommitList = commits;
        if (historyAdapter != null) historyAdapter.updateData(commits);
        if (historyTabView != null) {
            boolean empty = commits.isEmpty();
            View rv = historyTabView.findViewById(R.id.rv_history);
            View emptyView = historyTabView.findViewById(R.id.layout_empty_history);
            if (rv != null) rv.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (emptyView != null) emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
    }

    private void refreshHistory() {
        runGitTask(null, false, this::computeCommitLog, new GitTaskCallback<List<RevCommit>>() {
            @Override public void onSuccess(List<RevCommit> commits) { applyHistory(commits); }
            @Override public void onError(String message) { SketchwareUtil.toastError("Failed to load history: " + message); }
        });
    }

    private void setupHistoryTab(View view) {
        historyTabView = view;
        RecyclerView recyclerView = view.findViewById(R.id.rv_history);
        if (recyclerView == null) return;
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        androidx.core.view.ViewCompat.setNestedScrollingEnabled(recyclerView, true);
        recyclerView.setVerticalScrollBarEnabled(true);
        recyclerView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        historyAdapter = new HistoryAdapter(this::showCommitDetailsDialog);
        recyclerView.setAdapter(historyAdapter);
        applyHistory(lastCommitList);
    }

    private List<Ref> computeBranchList() throws Exception {
        return git.branchList().setListMode(ListBranchCommand.ListMode.ALL).call();
    }

    private void applyBranches(List<Ref> refs) {
        lastBranchList = refs;
        String current = lastStatusSummary.currentBranch;
        try { current = git.getRepository().getBranch(); } catch (Exception ignored) {}
        if (branchAdapter != null) branchAdapter.updateData(refs, current);
    }

    private void refreshBranches() {
        runGitTask(null, false, this::computeBranchList, new GitTaskCallback<List<Ref>>() {
            @Override public void onSuccess(List<Ref> refs) { applyBranches(refs); }
            @Override public void onError(String message) { SketchwareUtil.toastError("Failed to load branches: " + message); }
        });
    }

    private List<RemoteConfig> computeRemoteList() throws Exception {
        StoredConfig config = git.getRepository().getConfig();
        try { config.load(); } catch (Exception ignored) {}
        return RemoteConfig.getAllRemoteConfigs(config);
    }

    private void applyRemotes(List<RemoteConfig> remotes) {
        lastRemoteList = remotes;
        if (remoteAdapter != null) remoteAdapter.updateData(remotes);
    }

    private void refreshRemotes() {
        runGitTask(null, false, this::computeRemoteList, new GitTaskCallback<List<RemoteConfig>>() {
            @Override public void onSuccess(List<RemoteConfig> remotes) { applyRemotes(remotes); }
            @Override public void onError(String message) { SketchwareUtil.toastError("Failed to load remotes: " + message); }
        });
    }

    private void refreshAll() {
        refreshGitStatus();
        refreshHistory();
        refreshBranches();
        refreshRemotes();
    }

    private void refreshSourceThenAll() {
        if (git == null) return;
        showProgressDialog("Generating Sketchware Source Code...");
        gitExecutor.execute(() -> {
            try {
                regenerateSketchwareSource();
                mainHandler.post(() -> {
                    hideProgressDialog();
                    refreshAll();
                });
            } catch (Exception e) {
                e.printStackTrace();
                String friendly = GitErrorMapper.map(e);
                mainHandler.post(() -> {
                    hideProgressDialog();
                    SketchwareUtil.toastError("Failed to generate source: " + friendly);
                });
            }
        });
    }

    private void regenerateSketchwareSource() throws Exception {
        GitSourceExporter.regenerate(requireContext(), sc_id, repoDir);
    }

    private void commitAndPush(String rawMessage, boolean push) {
        String message = rawMessage == null ? "" : rawMessage.trim();
        if (git == null) return;
        
        SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);
        if (push && prefs.getBoolean("confirm_push", true)) {
            new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Confirm Push")
                .setMessage("Are you sure you want to commit and push to origin?")
                .setPositiveButton("Push", (d, w) -> executeCommit(message, true))
                .setNegativeButton("Cancel", null)
                .show();
        } else {
            executeCommit(message, push);
        }
    }
    
    private void executeCommit(String message, boolean push) {
        showProgressDialog("Checking working tree...");
        gitExecutor.execute(() -> {
            try {
                Status preStatus = git.status().call();
                boolean willCommit = !preStatus.isClean();
                if (willCommit && message.isEmpty()) {
                    throw new IllegalArgumentException("Enter a commit message before committing.");
                }

                if (willCommit) {
                    showProgressDialog("Staging changes...");
                    applyGitIgnore();
                    Status staged = git.status().call();
                    if (staged.getAdded().isEmpty() && staged.getChanged().isEmpty() && staged.getRemoved().isEmpty()) {
                        stageAll();
                    }

                    showProgressDialog("Committing...");
                    SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);
                    String name = prefs.getString("name", "Sketchware User");
                    String email = prefs.getString("email", "user@sketchware.neo");
                    git.commit().setAuthor(name, email).setCommitter(name, email).setMessage(message).call();
                }

                if (push) {
                    ObjectId localHead = git.getRepository().resolve(Constants.HEAD);
                    if (localHead == null) {
                        throw new IllegalStateException("Nothing to push.");
                    }

                    String remoteName = "origin";
                    List<RemoteConfig> remotes = RemoteConfig.getAllRemoteConfigs(git.getRepository().getConfig());
                    boolean hasRemote = false;
                    for (RemoteConfig rc : remotes) if (rc.getName().equals(remoteName)) { hasRemote = true; break; }
                    if (!hasRemote) throw new IllegalStateException("No remote repository configured.");

                    showProgressDialog("Fetching from remote...");
                    git.fetch().setRemote(remoteName).setCredentialsProvider(getCredentials()).call();

                    showProgressDialog("Pushing...");
                    String branch = git.getRepository().getBranch();
                    verifyAndPush(remoteName, branch, localHead);
                }

                mainHandler.post(() -> {
                    hideProgressDialog();
                    SketchwareUtil.toast(push ? "Commit & Push successful" : "Commit successful");
                    if (changesTabView != null) {
                        EditText et = changesTabView.findViewById(R.id.et_commit_message);
                        if (et != null) et.setText("");
                    }
                    refreshAll();
                });
            } catch (Exception e) {
                e.printStackTrace();
                String friendly = GitErrorMapper.map(e);
                mainHandler.post(() -> {
                    hideProgressDialog();
                    SketchwareUtil.toastError(friendly);
                    refreshGitStatus();
                });
            }
        });
    }

    private void verifyAndPush(String remoteName, String branch, ObjectId localHead) throws Exception {
        GitRemoteOperations.verifyAndPush(git, getCredentials(), remoteName, branch, localHead, null);
    }

    private void doFetch(boolean showToast) {
        runGitTask(showToast ? "Fetching..." : null, showToast,
                () -> git.fetch().setRemote("origin").setTagOpt(TagOpt.FETCH_TAGS).setCredentialsProvider(getCredentials()).call(),
                new GitTaskCallback<FetchResult>() {
                    @Override public void onSuccess(FetchResult result) {
                        int n = result.getTrackingRefUpdates().size();
                        if (showToast) SketchwareUtil.toast(n == 0 ? "Already up to date." : "Fetched \u2014 " + n + " ref(s) updated.");
                        refreshBranches(); refreshRemotes(); refreshGitStatus();
                    }
                    @Override public void onError(String message) { if (showToast) SketchwareUtil.toastError(message); }
                });
    }

    private String describePullResult(PullResult result) {
        return GitRemoteOperations.describePullResult(result);
    }

    private void doPull() {
        runGitTask("Pulling...", true,
                () -> {
                    Repository repo = git.getRepository();
                    ObjectId oldTree = repo.resolve("HEAD^{tree}");
                    PullResult result = git.pull()
                            .setRemote("origin")
                            .setRemoteBranchName(repo.getBranch())
                            .setCredentialsProvider(getCredentials())
                            .call();
                    if (result.isSuccessful()) syncPulledFiles(oldTree, repo.resolve("HEAD^{tree}"));
                    return result;
                },
                new GitTaskCallback<PullResult>() {
                    @Override public void onSuccess(PullResult result) {
                        MergeResult mr = result.getMergeResult();
                        boolean conflict = mr != null && mr.getMergeStatus() == MergeResult.MergeStatus.CONFLICTING;
                        String msg = describePullResult(result);
                        if (conflict) SketchwareUtil.toastError(msg); else SketchwareUtil.toast(msg);
                        refreshGitStatus(); refreshHistory(); refreshBranches();
                    }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                });
    }

    private void doPush() {
        runGitTask("Pushing...", true, () -> {
            String branch = git.getRepository().getBranch();
            ObjectId localHead = git.getRepository().resolve(Constants.HEAD);
            verifyAndPush("origin", branch, localHead);
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) { SketchwareUtil.toast("Push successful"); refreshGitStatus(); refreshBranches(); }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        });
    }

    private void syncPulledFiles(ObjectId oldTree, ObjectId newTree) throws Exception {
        if (oldTree == null || newTree == null || oldTree.equals(newTree)) return;
        FilePathUtil paths = new FilePathUtil();
        try (ObjectReader reader = git.getRepository().newObjectReader();
             DiffFormatter formatter = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
            formatter.setRepository(git.getRepository());
            CanonicalTreeParser before = new CanonicalTreeParser();
            before.reset(reader, oldTree);
            CanonicalTreeParser after = new CanonicalTreeParser();
            after.reset(reader, newTree);
            for (DiffEntry entry : formatter.scan(before, after)) {
                if (entry.getChangeType() == DiffEntry.ChangeType.DELETE) continue;
                String path = entry.getNewPath();
                if (path.startsWith("app/src/main/assets/")) {
                    copyToProject(path, new File(paths.getPathAssets(sc_id), path.substring(20)), true);
                } else if (path.startsWith("app/src/main/res/")) {
                    copyToProject(path, new File(paths.getPathResource(sc_id), path.substring(17)), false);
                } else if (path.startsWith("app/src/main/java/")) {
                    copyToProject(path, new File(paths.getPathJava(sc_id), new File(path).getName()), false);
                }
            }
        }
    }

    private void copyToProject(String path, File target, boolean allowNew) throws IOException {
        File source = new File(repoDir, path);
        if (!source.isFile() || (!allowNew && !target.isFile())) return;
        if (!target.getCanonicalPath().contains("/.sketchware/data/" + sc_id + "/files/")) return;
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create " + parent);
        }
        Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private void setupChangesTab(View view) {
        changesTabView = view;
        RecyclerView rvChanges = view.findViewById(R.id.rv_changes);
        rvChanges.setLayoutManager(new LinearLayoutManager(requireContext()));
        androidx.core.view.ViewCompat.setNestedScrollingEnabled(rvChanges, true);
        rvChanges.setVerticalScrollBarEnabled(true);
        rvChanges.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        View commitPanel = view.findViewById(R.id.bottom_commit_panel);
        rvChanges.addOnScrollListener(new RecyclerView.OnScrollListener() {
            private boolean hidden;

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 6 && !hidden) {
                    hidden = true;
                    commitPanel.animate().translationY(commitPanel.getHeight()).alpha(0f)
                            .setDuration(160).withEndAction(() -> commitPanel.setVisibility(View.GONE)).start();
                } else if (dy < -6 && hidden) {
                    hidden = false;
                    commitPanel.setVisibility(View.VISIBLE);
                    commitPanel.setAlpha(0f);
                    commitPanel.setTranslationY(commitPanel.getHeight());
                    commitPanel.animate().translationY(0f).alpha(1f).setDuration(180).start();
                }
            }
        });

        changesAdapter = new ChangesAdapter(new ChangesAdapter.ChangeActionCallback() {
            @Override public void onStageToggle(ChangesAdapter.GitFile file) { toggleStage(file); }
            @Override public void onDiscard(ChangesAdapter.GitFile file) { discardFile(file); }
            @Override public void onViewDiff(ChangesAdapter.GitFile file) { showDiffDialog(file); }
        });
        rvChanges.setAdapter(changesAdapter);
        if (!lastChangeList.isEmpty()) changesAdapter.updateData(lastChangeList);

        TextInputEditText etCommit = view.findViewById(R.id.et_commit_message);

        view.findViewById(R.id.btn_commit).setOnClickListener(v -> commitAndPush(etCommit.getText() != null ? etCommit.getText().toString() : "", false));
        view.findViewById(R.id.btn_commit_push).setOnClickListener(v -> commitAndPush(etCommit.getText() != null ? etCommit.getText().toString() : "", true));
        View commitBranch = view.findViewById(R.id.tv_commit_branch);
        if (commitBranch != null) commitBranch.setOnClickListener(v -> showBranchPicker());
        View commitBranchArrow = view.findViewById(R.id.btn_commit_branch);
        if (commitBranchArrow != null) commitBranchArrow.setOnClickListener(v -> showBranchPicker());

        view.findViewById(R.id.btn_stage_all).setOnClickListener(v -> runGitTask("Staging changes...", true, () -> {
            applyGitIgnore();
            stageAll();
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) { refreshGitStatus(); }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        }));

        view.findViewById(R.id.btn_unstage_all).setOnClickListener(v -> runGitTask("Unstaging changes...", true, () -> {
            git.reset().call();
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) { refreshGitStatus(); }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        }));
        
        TextInputEditText searchChanges = view.findViewById(R.id.et_search_changes);
        searchChanges.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { } 
        });
    }

    private void toggleStage(ChangesAdapter.GitFile file) {
        runGitTask(null, false, () -> {
            if ("Renamed".equals(file.statusLabel)) {
                if (file.isStaged) {
                    git.reset().addPath(file.path).call();
                    if (file.oldPath != null) git.reset().addPath(file.oldPath).call();
                } else {
                    git.add().addFilepattern(file.path).call();
                    if (file.oldPath != null) git.rm().addFilepattern(file.oldPath).call();
                }
            } else if (file.isStaged) {
                git.reset().addPath(file.path).call();
            } else if ("Deleted".equals(file.statusLabel)) {
                git.rm().addFilepattern(file.path).call();
            } else {
                git.add().addFilepattern(file.path).call();
            }
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) { refreshGitStatus(); }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        });
    }

    private void discardFile(ChangesAdapter.GitFile file) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Discard changes?")
                .setMessage("This will permanently discard changes to \"" + file.filename + "\". This cannot be undone.")
                .setPositiveButton("Discard", (d, w) -> runGitTask("Discarding...", false, () -> {
                    if (file.isStaged) {
                        try {
                            git.reset().addPath(file.path).call();
                            if (file.oldPath != null) git.reset().addPath(file.oldPath).call();
                        } catch (Exception ignored) {}
                    }
                    String label = file.statusLabel;
                    if ("Untracked".equals(label) || "Added".equals(label)) {
                        File f = new File(repoDir, file.path);
                        if (f.exists() && !f.delete()) throw new IllegalStateException("Could not delete file: " + file.path);
                    } else {
                        git.checkout().addPath(file.path).call();
                    }
                    return null;
                }, new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { refreshGitStatus(); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String computeDiffText(ChangesAdapter.GitFile file) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DiffFormatter df = new DiffFormatter(out)) {
            Repository repository = git.getRepository();
            df.setRepository(repository);
            df.setContext(3);
            df.setDiffComparator(RawTextComparator.DEFAULT);
            List<DiffEntry> entries;
            if ("Untracked".equals(file.statusLabel)) {
                File target = new File(repoDir, file.path).getCanonicalFile();
                if (!target.toPath().startsWith(repoDir.getCanonicalFile().toPath())) throw new IOException("The selected path is outside the Git workspace.");
                if (!target.isFile()) return "File not found.";
                if (target.length() > 200_000) return "File too large to preview (" + (target.length() / 1024) + " KB).";
                entries = df.scan(new EmptyTreeIterator(), new FileTreeIterator(repository));
                List<DiffEntry> matching = new ArrayList<>();
                for (DiffEntry entry : entries) if (file.path.equals(entry.getNewPath())) matching.add(entry);
                entries = matching;
            } else {
                entries = git.diff().setCached(file.isStaged).setPathFilter(PathFilter.create(file.path)).call();
            }
            if (entries.isEmpty()) return "No textual differences found (the file may be binary or unchanged).";
            for (DiffEntry entry : entries) df.format(entry);
        }
        String result = out.toString("UTF-8");
        return result.isEmpty() ? "No textual differences (binary file?)." : result;
    }

    private void showDiffDialog(ChangesAdapter.GitFile file) {
        runGitTask("Loading diff...", true, () -> computeDiffText(file), new GitTaskCallback<String>() {
            @Override public void onSuccess(String diffText) {
                TextView tv = new TextView(requireContext());
                tv.setText(formatDiffForDisplay(diffText));
                tv.setTypeface(android.graphics.Typeface.MONOSPACE);
                tv.setTextSize(12f);
                tv.setLineSpacing(SketchwareUtil.dpToPx(2), 1.02f);
                tv.setIncludeFontPadding(false);
                tv.setTextIsSelectable(true);
                int pad = SketchwareUtil.dpToPx(16);
                tv.setPadding(pad, pad, pad, pad);
                ScrollView scroll = new ScrollView(requireContext());
                scroll.addView(tv);
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(file.filename)
                        .setView(scroll)
                        .setPositiveButton("Close", null)
                        .show();
            }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        });
    }

    private CharSequence formatDiffForDisplay(String diffText) {
        String source = diffText == null ? "" : diffText;
        android.text.SpannableStringBuilder styled = new android.text.SpannableStringBuilder(source);
        android.content.Context context = requireContext();
        int added = ThemeUtils.getColor(context, R.attr.colorPrimary);
        int removed = ThemeUtils.getColor(context, R.attr.colorError);
        int meta = ThemeUtils.getColor(context, R.attr.colorOnSurfaceVariant);
        int title = ThemeUtils.getColor(context, R.attr.colorOnSurface);
        int addedBg = androidx.core.graphics.ColorUtils.setAlphaComponent(added, 24);
        int removedBg = androidx.core.graphics.ColorUtils.setAlphaComponent(removed, 24);
        int metaBg = androidx.core.graphics.ColorUtils.setAlphaComponent(meta, 18);
        int start = 0;
        int changeGroupStart = -1;
        int changeGroupEnd = -1;
        char changeGroupType = 0;
        while (start < source.length()) {
            int end = source.indexOf('\n', start);
            if (end < 0) end = source.length();
            if (end > start) {
                String line = source.substring(start, end);
                char first = line.charAt(0);
                char lineType = first == '+' && !line.startsWith("+++") ? '+'
                        : first == '-' && !line.startsWith("---") ? '-' : 0;
                if (lineType != changeGroupType) {
                    applyDiffChangeGroup(styled, changeGroupStart, changeGroupEnd, changeGroupType, added, removed);
                    changeGroupStart = lineType == 0 ? -1 : start;
                    changeGroupType = lineType;
                }
                if (lineType != 0) changeGroupEnd = end;

                if (line.startsWith("diff --") || line.startsWith("--- ") || line.startsWith("+++ ")) {
                    styled.setSpan(new android.text.style.ForegroundColorSpan(title), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (lineType == '+') {
                    styled.setSpan(new android.text.style.ForegroundColorSpan(added), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new android.text.style.BackgroundColorSpan(addedBg), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (lineType == '-') {
                    styled.setSpan(new android.text.style.ForegroundColorSpan(removed), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new android.text.style.BackgroundColorSpan(removedBg), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (first == '@' || line.startsWith("index ")) {
                    styled.setSpan(new android.text.style.ForegroundColorSpan(meta), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new android.text.style.BackgroundColorSpan(metaBg), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            start = end + 1;
        }
        applyDiffChangeGroup(styled, changeGroupStart, changeGroupEnd, changeGroupType, added, removed);
        return styled;
    }

    private void applyDiffChangeGroup(android.text.SpannableStringBuilder text, int start, int end,
                                      char type, int added, int removed) {
        if (start < 0 || end <= start) return;
        int color = type == '+' ? added : removed;
        text.setSpan(new android.text.style.QuoteSpan(color), start, end,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void showCommitDetailsDialog(RevCommit commit) {
        String hash = commit.getName();
        String shortHash = hash.substring(0, 7);
        String author = commit.getAuthorIdent().getName() + " <" + commit.getAuthorIdent().getEmailAddress() + ">";
        String date = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(commit.getCommitTime() * 1000L));
        
        SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);
        boolean showStats = prefs.getBoolean("show_diff", false);
        
        String details = "Hash: " + shortHash + "\nAuthor: " + author + "\nDate: " + date + "\n\n" + commit.getFullMessage();
        if (showStats) {
            try { details += "\n\n" + buildCommitDiffStats(commit); }
            catch (Exception e) { details += "\n\nDiff stats unavailable: " + GitErrorMapper.map(e); }
        }

        TextView tv = new TextView(requireContext());
        tv.setText(details);
        tv.setTextIsSelectable(true);
        int pad = SketchwareUtil.dpToPx(20);
        tv.setPadding(pad, pad, pad, pad);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Commit Details")
                .setView(tv)
                .setPositiveButton("Copy Hash", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Commit Hash", hash));
                        SketchwareUtil.toast("Hash copied");
                    }
                })
                .setNegativeButton("Close", null)
                .setNeutralButton("Revert", (d, w) -> confirmRevert(commit))
                .show();
    }

    private String buildCommitDiffStats(RevCommit commit) throws Exception {
        int files = 0, insertions = 0, deletions = 0;
        try (DiffFormatter formatter = new DiffFormatter(DisabledOutputStream.INSTANCE);
             ObjectReader reader = git.getRepository().newObjectReader();
             RevWalk walk = new RevWalk(git.getRepository())) {
            RevCommit parsedCommit = walk.parseCommit(commit.getId());
            formatter.setRepository(git.getRepository());
            formatter.setDiffComparator(RawTextComparator.DEFAULT);
            AbstractTreeIterator oldTree;
            if (parsedCommit.getParentCount() == 0) oldTree = new EmptyTreeIterator();
            else {
                RevCommit parsedParent = walk.parseCommit(parsedCommit.getParent(0).getId());
                CanonicalTreeParser parent = new CanonicalTreeParser();
                parent.reset(reader, parsedParent.getTree());
                oldTree = parent;
            }
            CanonicalTreeParser current = new CanonicalTreeParser();
            current.reset(reader, parsedCommit.getTree());
            List<DiffEntry> entries = formatter.scan(oldTree, current);
            files = entries.size();
            for (DiffEntry entry : entries) {
                org.eclipse.jgit.patch.FileHeader header = formatter.toFileHeader(entry);
                for (org.eclipse.jgit.diff.Edit edit : header.toEditList()) {
                    insertions += edit.getEndB() - edit.getBeginB();
                    deletions += edit.getEndA() - edit.getBeginA();
                }
            }
        }
        return "Changes\n" + files + " files changed, " + insertions + " insertions(+), " + deletions + " deletions(-)";
    }

    private void confirmRevert(RevCommit commit) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Revert commit?")
                .setMessage("This creates a new commit that undoes \"" + commit.getShortMessage() + "\".")
                .setPositiveButton("Revert", (d, w) -> runGitTask("Reverting commit...", true, () -> {
                    RevCommit result = git.revert().include(commit).call();
                    if (result == null) {
                        throw new IllegalStateException("Merge conflict detected. Resolve conflicts in the Changes tab, then commit to finish the revert.");
                    }
                    return null;
                }, new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { SketchwareUtil.toast("Commit reverted"); refreshGitStatus(); refreshHistory(); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupBranchesTab(View view) {
        RecyclerView rvBranches = view.findViewById(R.id.rv_branches);
        androidx.core.view.ViewCompat.setNestedScrollingEnabled(rvBranches, true);
        rvBranches.setVerticalScrollBarEnabled(true);
        rvBranches.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        rvBranches.setLayoutManager(new LinearLayoutManager(requireContext()));
        branchAdapter = new GitBranchAdapter(new GitBranchAdapter.BranchActionCallback() {
            @Override public void onCheckout(Ref ref) { checkoutBranch(ref); }
            @Override public void onRename(Ref ref) { renameBranchDialog(ref); }
            @Override public void onDelete(Ref ref) { confirmDeleteBranch(ref); }
        });
        rvBranches.setAdapter(branchAdapter);
        if (!lastBranchList.isEmpty()) branchAdapter.updateData(lastBranchList, lastStatusSummary.currentBranch);

        TextInputEditText searchBranch = view.findViewById(R.id.et_search_branch);
        searchBranch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (branchAdapter != null) branchAdapter.filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        view.findViewById(R.id.fab_new_branch).setOnClickListener(v -> showNewBranchDialog());
    }

    private void checkoutBranch(Ref ref) {
        String full = ref.getName();
        String shortName = full.replace("refs/heads/", "").replace("refs/remotes/", "");
        boolean isRemote = full.startsWith("refs/remotes/");
        runGitTask("Checking out " + shortName + "...", true, () -> {
            if (isRemote) {
                String localName = shortName.contains("/") ? shortName.substring(shortName.indexOf('/') + 1) : shortName;
                boolean localExists = false;
                for (Ref r : git.branchList().call()) {
                    if (r.getName().equals("refs/heads/" + localName)) { localExists = true; break; }
                }
                git.checkout().setName(localName).setCreateBranch(!localExists).setStartPoint(full).call();
            } else {
                git.checkout().setName(shortName).call();
            }
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) {
                SketchwareUtil.toast("Switched to " + shortName);
                refreshGitStatus(); refreshHistory(); refreshBranches();
            }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        });
    }

    private String isValidNewBranchName(String name) {
        if (name.isEmpty()) return "Branch name is required";
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9._/-]*") || name.endsWith(".lock") || name.contains("..") || name.endsWith("/") || name.endsWith(".")) {
            return "Invalid branch name";
        }
        for (Ref r : lastBranchList) {
            String shortName = r.getName().replace("refs/heads/", "").replace("refs/remotes/", "");
            if (shortName.equalsIgnoreCase(name)) return "Branch already exists";
        }
        return null;
    }

    private void showNewBranchDialog() {
        showValidatedInputDialog("New Branch", "Branch Name", "", this::isValidNewBranchName, name ->
                runGitTask("Creating branch...", true, () -> { git.branchCreate().setName(name).call(); return null; },
                        new GitTaskCallback<Void>() {
                            @Override public void onSuccess(Void r) { SketchwareUtil.toast("Branch created"); refreshBranches(); }
                            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                        }));
    }

    private void renameBranchDialog(Ref ref) {
        String oldName = ref.getName().replace("refs/heads/", "");
        showValidatedInputDialog("Rename Branch", "Branch Name", oldName, this::isValidNewBranchName, newName ->
                runGitTask("Renaming branch...", true, () -> { git.branchRename().setOldName(oldName).setNewName(newName).call(); return null; },
                        new GitTaskCallback<Void>() {
                            @Override public void onSuccess(Void r) { SketchwareUtil.toast("Branch renamed"); refreshBranches(); refreshGitStatus(); }
                            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                        }));
    }

    private void confirmDeleteBranch(Ref ref) {
        String name = ref.getName().replace("refs/heads/", "");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete branch?")
                .setMessage("Delete local branch \"" + name + "\"? This cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> doDeleteBranch(name, false))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void doDeleteBranch(String name, boolean force) {
        runGitTask("Deleting branch...", true, () -> { git.branchDelete().setBranchNames(name).setForce(force).call(); return null; },
                new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { SketchwareUtil.toast("Branch deleted"); refreshBranches(); }
                    @Override public void onError(String message) {
                        if (!force && message != null && message.toLowerCase(Locale.getDefault()).contains("not fully merged")) {
                            new MaterialAlertDialogBuilder(requireContext())
                                    .setTitle("Branch not fully merged")
                                    .setMessage("\"" + name + "\" has unmerged changes. Force delete anyway?")
                                    .setPositiveButton("Force Delete", (d, w) -> doDeleteBranch(name, true))
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        } else {
                            SketchwareUtil.toastError(message);
                        }
                    }
                });
    }

    private void setupRemotesTab(View view) {
        RecyclerView rvRemotes = view.findViewById(R.id.rv_remotes);
        androidx.core.view.ViewCompat.setNestedScrollingEnabled(rvRemotes, true);
        rvRemotes.setVerticalScrollBarEnabled(true);
        rvRemotes.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        rvRemotes.setLayoutManager(new LinearLayoutManager(requireContext()));
        remoteAdapter = new GitRemoteAdapter(new GitRemoteAdapter.RemoteActionCallback() {
            @Override public void onEdit(RemoteConfig remote) { editRemoteDialog(remote); }
            @Override public void onRemove(RemoteConfig remote) { confirmRemoveRemote(remote); }
            @Override public void onTestConnection(RemoteConfig remote) { testConfiguredRemote(remote); }
        });
        rvRemotes.setAdapter(remoteAdapter);
        if (!lastRemoteList.isEmpty()) remoteAdapter.updateData(lastRemoteList);

        view.findViewById(R.id.btn_git_fetch).setOnClickListener(v -> doFetch(true));
        view.findViewById(R.id.btn_git_pull).setOnClickListener(v -> doPull());
        view.findViewById(R.id.btn_git_push).setOnClickListener(v -> doPush());

        view.findViewById(R.id.fab_add_remote).setOnClickListener(v ->
                showRemoteDialog(null, (name, url) -> runGitTask("Adding remote...", true, () -> {
                    git.remoteAdd().setName(name).setUri(new URIish(url)).call();
                    return null;
                }, new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { SketchwareUtil.toast("Remote added"); refreshRemotes(); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                })));
    }

    private void editRemoteDialog(RemoteConfig remote) {
        showRemoteDialog(remote, (name, url) -> runGitTask("Updating remote...", true, () -> {
            git.remoteSetUrl().setRemoteName(remote.getName()).setRemoteUri(new URIish(url)).call();
            try {
                org.eclipse.jgit.api.RemoteSetUrlCommand cmd = git.remoteSetUrl();
                cmd.setRemoteName(remote.getName());
                cmd.setRemoteUri(new URIish(url));
                cmd.setPush(true);
                cmd.call();
            } catch (Exception ignored) {}
            return null;
        }, new GitTaskCallback<Void>() {
            @Override public void onSuccess(Void r) { SketchwareUtil.toast("Remote updated"); refreshRemotes(); }
            @Override public void onError(String message) { SketchwareUtil.toastError(message); }
        }));
    }

    private void confirmRemoveRemote(RemoteConfig remote) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Remove remote?")
                .setMessage("Remove remote \"" + remote.getName() + "\"? This only affects your local configuration.")
                .setPositiveButton("Remove", (d, w) -> runGitTask("Removing remote...", true, () -> {
                    git.remoteRemove().setRemoteName(remote.getName()).call();
                    return null;
                }, new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { SketchwareUtil.toast("Remote removed"); refreshRemotes(); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void testConfiguredRemote(RemoteConfig remote) {
        runGitTask("Testing connection...", true,
                () -> git.lsRemote().setRemote(remote.getName()).setCredentialsProvider(getCredentials()).call().size(),
                new GitTaskCallback<Integer>() {
                    @Override public void onSuccess(Integer count) { SketchwareUtil.toast("Connection OK \u2014 " + count + " ref(s) found"); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                });
    }

    private void testRemoteUrlConnection(String url) {
        runGitTask("Testing connection...", true,
                () -> Git.lsRemoteRepository().setRemote(url).setCredentialsProvider(getCredentials()).call().size(),
                new GitTaskCallback<Integer>() {
                    @Override public void onSuccess(Integer count) { SketchwareUtil.toast("Connection OK \u2014 " + count + " ref(s) found"); }
                    @Override public void onError(String message) { SketchwareUtil.toastError(message); }
                });
    }

    private String validateRemoteName(String name) {
        if (name.isEmpty()) return "Remote name is required";
        if (!name.matches("[A-Za-z0-9._-]+")) return "Invalid remote name";
        for (RemoteConfig rc : lastRemoteList) if (rc.getName().equalsIgnoreCase(name)) return "Remote already exists";
        return null;
    }

    private String validateRemoteUrl(String url) {
        if (url.isEmpty()) return "Remote URL is required";
        boolean looksValid = url.matches("^(https?|git|ssh)://.+") || url.matches("^[\\w.-]+@[\\w.-]+:.+");
        return looksValid ? null : "Enter a valid Git URL";
    }

    private interface OnRemoteSaved { void onSave(String name, String url); }

    private void showRemoteDialog(@Nullable RemoteConfig existing, OnRemoteSaved listener) {
        boolean isEdit = existing != null;
        String initialName = isEdit ? existing.getName() : "";
        String initialUrl = isEdit && !existing.getURIs().isEmpty() ? existing.getURIs().get(0).toString() : "";

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int hPad = SketchwareUtil.dpToPx(24), tPad = SketchwareUtil.dpToPx(16);
        layout.setPadding(hPad, tPad, hPad, 0);

        TextInputLayout tilName = new TextInputLayout(requireContext());
        tilName.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText etName = new TextInputEditText(requireContext());
        etName.setHint("Remote Name (e.g. origin)");
        etName.setText(initialName);
        etName.setEnabled(!isEdit);
        tilName.addView(etName);
        layout.addView(tilName, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextInputLayout tilUrl = new TextInputLayout(requireContext());
        tilUrl.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText etUrl = new TextInputEditText(requireContext());
        etUrl.setHint("Remote URL (https://github.com/...)");
        etUrl.setText(initialUrl);
        tilUrl.addView(etUrl);
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        urlLp.topMargin = SketchwareUtil.dpToPx(12);
        layout.addView(tilUrl, urlLp);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(isEdit ? "Edit Remote" : "Add Remote")
                .setView(layout)
                .setPositiveButton(isEdit ? "Save" : "Add", null)
                .setNeutralButton("Test Connection", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);

            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);

            Runnable validate = () -> {
                String name = etName.getText().toString().trim();
                String url = etUrl.getText().toString().trim();
                String nameError = isEdit ? null : validateRemoteName(name);
                String urlError = validateRemoteUrl(url);
                tilName.setError(nameError);
                tilUrl.setError(urlError);
                positive.setEnabled(nameError == null && urlError == null);
                neutral.setEnabled(urlError == null && !url.isEmpty());
            };
            TextWatcher watcher = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { validate.run(); }
                @Override public void afterTextChanged(Editable s) {}
            };
            etName.addTextChangedListener(watcher);
            etUrl.addTextChangedListener(watcher);
            validate.run();

            positive.setOnClickListener(v -> {
                listener.onSave(etName.getText().toString().trim(), etUrl.getText().toString().trim());
                dialog.dismiss();
            });
            neutral.setOnClickListener(v -> testRemoteUrlConnection(etUrl.getText().toString().trim()));
        });
        dialog.show();
    }

    private void setupSettingsTab(View view) {
        View scroll = view.findViewById(R.id.git_settings_scroll);
        if (scroll instanceof androidx.core.widget.NestedScrollView) {
            ((androidx.core.widget.NestedScrollView) scroll).setFillViewport(true);
            androidx.core.view.ViewCompat.setNestedScrollingEnabled(scroll, true);
        }
        SharedPreferences prefs = requireActivity().getSharedPreferences("git_config", Context.MODE_PRIVATE);

        TextInputEditText etName = view.findViewById(R.id.et_git_name);
        TextInputEditText etEmail = view.findViewById(R.id.et_git_email);
        TextInputEditText etToken = view.findViewById(R.id.et_git_token);

        MaterialSwitch autoFetch = view.findViewById(R.id.switch_auto_fetch);
        MaterialSwitch confirmPush = view.findViewById(R.id.switch_confirm_push);
        MaterialSwitch showDiff = view.findViewById(R.id.switch_show_diff);

        etName.setText(prefs.getString("name", ""));
        etEmail.setText(prefs.getString("email", ""));
        etToken.setText(prefs.getString("token", ""));

        autoFetch.setChecked(prefs.getBoolean("auto_fetch", false));
        confirmPush.setChecked(prefs.getBoolean("confirm_push", true));
        showDiff.setChecked(prefs.getBoolean("show_diff", false));

        view.findViewById(R.id.btn_save_settings).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String token = etToken.getText().toString().trim();

            prefs.edit()
                 .putString("name", name)
                 .putString("email", email)
                 .putString("token", token)
                 .putBoolean("auto_fetch", autoFetch.isChecked())
                 .putBoolean("confirm_push", confirmPush.isChecked())
                 .putBoolean("show_diff", showDiff.isChecked())
                 .apply();

            if (git != null) {
                runGitTask(null, false, () -> {
                    StoredConfig config = git.getRepository().getConfig();
                    config.setString("user", null, "name", name);
                    config.setString("user", null, "email", email);
                    config.save();
                    return null;
                }, new GitTaskCallback<Void>() {
                    @Override public void onSuccess(Void r) { SketchwareUtil.toast("Settings Saved"); }
                    @Override public void onError(String message) { SketchwareUtil.toastError("Settings saved, but git config update failed: " + message); }
                });
            } else {
                SketchwareUtil.toast("Settings Saved");
            }
        });

        view.findViewById(R.id.btn_remove_repo).setOnClickListener(v -> {
            new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Danger Zone")
                .setMessage("Are you sure you want to permanently delete the Git repository from this project? This cannot be undone.")
                .setPositiveButton("Remove Repository", (d, w) -> {
                    FileUtil.deleteFile(repoDir.getAbsolutePath());
                    SketchwareUtil.toast("Repository removed");
                    dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }

    private interface NameValidator { String validate(String text); } 
    private interface OnValidatedSave { void onSave(String text); }

    private void showValidatedInputDialog(String title, String hint, String defaultText, NameValidator validator, OnValidatedSave listener) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int hPad = SketchwareUtil.dpToPx(24), tPad = SketchwareUtil.dpToPx(16);
        layout.setPadding(hPad, tPad, hPad, 0);

        TextInputLayout til = new TextInputLayout(requireContext());
        til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText et = new TextInputEditText(requireContext());
        et.setText(defaultText);
        et.setHint(hint);
        til.addView(et);
        layout.addView(til, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> listener.onSave(et.getText().toString().trim()))
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            et.requestFocus();
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            TextWatcher watcher = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                    String error = validator.validate(s.toString().trim());
                    til.setError(error);
                    positive.setEnabled(error == null);
                }
                @Override public void afterTextChanged(Editable s) {}
            };
            et.addTextChangedListener(watcher);
            watcher.onTextChanged(et.getText(), 0, 0, 0);
        });
        dialog.show();
    }

    @Override
    public void onDestroy() {
        if (sheetBehavior != null) sheetBehavior = null;
        gitExecutor.shutdownNow();
        super.onDestroy();
    }

    private class GitPagerAdapter extends PagerAdapter {
        private final LayoutInflater inflater;
        GitPagerAdapter(Context context) { this.inflater = LayoutInflater.from(context); }
        @Override public int getCount() { return tabTitles.length; }
        @NonNull @Override public Object instantiateItem(@NonNull ViewGroup container, int position) {
            View view;
            if (position == 0) { view = inflater.inflate(R.layout.tab_git_changes, container, false); setupChangesTab(view); }
            else if (position == 1) { view = inflater.inflate(R.layout.tab_git_history, container, false); setupHistoryTab(view); }
            else if (position == 2) { view = inflater.inflate(R.layout.tab_git_branches, container, false); setupBranchesTab(view); }
            else if (position == 3) { view = inflater.inflate(R.layout.tab_git_remotes, container, false); setupRemotesTab(view); }
            else { view = inflater.inflate(R.layout.tab_git_settings, container, false); setupSettingsTab(view); }
            container.addView(view); return view;
        }
        @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) { return view == object; }
        @Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) { container.removeView((View) object); }
        @Nullable @Override public CharSequence getPageTitle(int position) { return tabTitles[position]; }
    }
}
