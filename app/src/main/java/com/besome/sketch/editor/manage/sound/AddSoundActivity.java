package com.besome.sketch.editor.manage.sound;

import android.app.Activity;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.besome.sketch.beans.ProjectResourceBean;
import com.besome.sketch.lib.base.BaseDialogActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Timer;
import java.util.TimerTask;

import a.a.a.Qp;
import a.a.a.WB;
import a.a.a.bB;
import a.a.a.uq;
import a.a.a.yy;
import mod.hey.studios.util.Helper;
import mod.jbk.util.LogUtil;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageSoundAddBinding;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class AddSoundActivity extends BaseDialogActivity implements View.OnClickListener {
    private ManageSoundAddBinding binding;

    private static final int REQUEST_CODE_SOUND_PICKER = 218;

    private CheckBox addToCollection;
    private TextInputEditText soundName;
    private TextView nowPlayingFilename;
    private TextView nowPlayingProgress;
    private TextView nowPlayingTotalDuration;
    private ImageView albumCover;
    private ImageView playPause;
    private MediaPlayer nowPlayingPlayer;
    private TimerTask nowPlayingProgressUpdater;
    private SeekBar nowPlayingProgressBar;
    private WB soundNameValidator;
    private String sc_id;
    private String soundsDirectory;
    private MaterialCardView nowPlayingContainer;
    private LinearLayout guide;
    private MaterialCardView selectFile;
    private Timer timer = new Timer();
    private Uri soundUri = null;
    private boolean isSoundPlayable = false;
    private boolean editingSound = false;

    @Override
    public void finish() {
        if (timer != null) {
            timer.cancel();
        }
        if (nowPlayingPlayer != null) {
            if (nowPlayingPlayer.isPlaying()) {
                nowPlayingPlayer.stop();
            }
            nowPlayingPlayer.release();
            nowPlayingPlayer = null;
        }
        super.finish();
    }

    private void pickSound() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        startActivityForResult(Intent.createChooser(intent, getString(R.string.common_word_choose)), REQUEST_CODE_SOUND_PICKER);
    }

    private void playOrPause() {
        if (nowPlayingPlayer.isPlaying()) {
            pauseNowPlaying();
        } else {
            nowPlayingPlayer.start();
            startNowPlayingProgressUpdater();
            playPause.setImageResource(R.drawable.ic_mtrl_circle_pause);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_SOUND_PICKER && selectFile != null) {
            selectFile.setEnabled(true);
            Uri intentData;
            if (resultCode == Activity.RESULT_OK && data != null && (intentData = data.getData()) != null) {
                editingSound = false;
                playSound(intentData);
            }
        }
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();

        if (id == R.id.common_dialog_cancel_button) {
            finish();
        } else if (id == R.id.common_dialog_ok_button) {
            saveSound();
        } else if (id == R.id.play) {
            playOrPause();
        } else if (id == R.id.select_file) {
            selectFile.setEnabled(false);
            pickSound();
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ManageSoundAddBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        e(getString(R.string.design_manager_sound_title_add_sound));
        d(getString(R.string.common_word_save));
        b(getString(R.string.common_word_cancel));

        Intent intent = getIntent();
        ArrayList<String> existingSoundNames = intent.getStringArrayListExtra("sound_names");
        sc_id = intent.getStringExtra("sc_id");
        soundsDirectory = intent.getStringExtra("dir_path");
        int requestCode = intent.getIntExtra("request_code", -1);
        nowPlayingFilename = binding.fileName;
        nowPlayingProgress = binding.currentTime;
        nowPlayingTotalDuration = binding.fileLength;
        nowPlayingContainer = binding.layoutControl;
        guide = binding.layoutGuide;
        addToCollection = binding.chkCollection;
        selectFile = binding.selectFile;
        playPause = binding.play;
        albumCover = binding.imgAlbum;
        nowPlayingProgressBar = binding.seek;
        nowPlayingContainer.setVisibility(View.GONE);
        TextInputLayout soundInputLayout = binding.tiInput;
        soundName = binding.edInput;
        soundNameValidator = new WB(this, soundInputLayout, uq.b, existingSoundNames);
        playPause.setEnabled(false);
        playPause.setOnClickListener(this);
        nowPlayingProgressBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                if (nowPlayingPlayer != null && nowPlayingPlayer.isPlaying() && timer != null) {
                    timer.cancel();
                }
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (nowPlayingPlayer != null) {
                    nowPlayingPlayer.seekTo(seekBar.getProgress() * 100);
                    if (nowPlayingPlayer.isPlaying()) {
                        startNowPlayingProgressUpdater();
                    }
                } else {
                    seekBar.setProgress(0);
                }
            }
        });
        selectFile.setOnClickListener(this);
        r.setOnClickListener(this);
        s.setOnClickListener(this);
        if (requestCode == 270) {
            e(getString(R.string.design_manager_sound_title_edit_sound));
            ProjectResourceBean projectResourceBean = intent.getParcelableExtra("project_resource");
            ArrayList<String> editableSoundNames = existingSoundNames == null
                    ? new ArrayList<>() : new ArrayList<>(existingSoundNames);
            editableSoundNames.remove(projectResourceBean.resName);
            soundNameValidator = new WB(this, soundInputLayout, uq.b, editableSoundNames);
            soundName.setText(projectResourceBean.resName);
            soundName.setEnabled(true);
            addToCollection.setEnabled(false);
            String soundPath;
            if (projectResourceBean.isNew) {
                soundPath = projectResourceBean.resFullName;
            } else {
                soundPath = getSoundFilePath(projectResourceBean);
            }
            editingSound = true;
            playSound(Uri.fromFile(new File(soundPath)));
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        pauseNowPlaying();
    }

    private void saveSound() {
        if (!isSoundValid(soundNameValidator)) return;

        String requestedName = Helper.getText(soundName);
        if (soundUri != null && "file".equalsIgnoreCase(soundUri.getScheme())) {
            File source = new File(soundUri.getPath());
            String sourceName = source.getName();
            int extensionStart = sourceName.lastIndexOf('.');
            String extension = extensionStart >= 0 ? sourceName.substring(extensionStart) : ".mp3";
            try {
                File temporaryFile = File.createTempFile("sound_edit_", extension, getCacheDir());
                new Thread(() -> {
                    try (FileInputStream input = new FileInputStream(source);
                         FileOutputStream output = new FileOutputStream(temporaryFile)) {
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        output.flush();
                        runOnUiThread(() -> completeSoundSave(requestedName, temporaryFile));
                    } catch (IOException error) {
                        temporaryFile.delete();
                        runOnUiThread(() -> SketchwareUtil.toastError("Could not prepare the edited sound: " + error.getMessage()));
                    }
                }).start();
            } catch (IOException error) {
                SketchwareUtil.toastError("Could not prepare the edited sound: " + error.getMessage());
            }
            return;
        }

        SketchwareUtil.copySafDocumentToTempFile(soundUri, this,
                FileUtil.getFileExtension(getFilenameOfPickedFile(soundUri)),
                tempFile -> completeSoundSave(requestedName, tempFile),
                error -> SketchwareUtil.toastError("Error while loading sound: " + error.getMessage()));
    }

    private void completeSoundSave(String requestedName, File temporaryFile) {
        ProjectResourceBean projectResourceBean = new ProjectResourceBean(
                ProjectResourceBean.PROJECT_RES_TYPE_FILE, requestedName, temporaryFile.getAbsolutePath());
        projectResourceBean.savedPos = 1;
        projectResourceBean.isNew = true;
        if (addToCollection.isChecked()) {
            try {
                Qp.g().a(sc_id, projectResourceBean);
                bB.a(this, getString(R.string.design_manager_message_add_complete), 1).show();
                finish();
            } catch (Exception error) {
                if (error instanceof yy) {
                    String message = error.getMessage();
                    int messageId = switch (message) {
                        case "duplicate_name" -> R.string.collection_duplicated_name;
                        case "file_no_exist" -> R.string.collection_no_exist_file;
                        case "fail_to_copy" -> R.string.collection_failed_to_copy;
                        default -> 0;
                    };
                    if (messageId != 0) {
                        bB.a(this, getString(messageId), bB.TOAST_WARNING).show();
                    }
                } else {
                    throw error;
                }
            }
        } else {
            Intent intent = new Intent();
            intent.putExtra("project_resource", projectResourceBean);
            setResult(Activity.RESULT_OK, intent);
            finish();
        }
    }

    private void pauseNowPlaying() {
        if (nowPlayingPlayer != null && nowPlayingPlayer.isPlaying()) {
            timer.cancel();
            nowPlayingPlayer.pause();
            playPause.setImageResource(R.drawable.ic_mtrl_circle_play);
        }
    }

    private void startNowPlayingProgressUpdater() {
        timer = new Timer();
        nowPlayingProgressUpdater = new TimerTask() {
            @Override
            public void run() {
                runOnUiThread(() -> {
                    if (nowPlayingPlayer == null) {
                        timer.cancel();
                    } else {
                        int currentPosition = nowPlayingPlayer.getCurrentPosition() / 1000;
                        nowPlayingProgress.setText(String.format("%d:%02d", currentPosition / 60, currentPosition % 60));
                        nowPlayingProgressBar.setProgress(nowPlayingPlayer.getCurrentPosition() / 100);
                    }
                });
            }
        };
        timer.schedule(nowPlayingProgressUpdater, 100L, 100L);
    }

    private String getSoundFilePath(ProjectResourceBean projectResourceBean) {
        String str = projectResourceBean.resFullName;
        String substring = str.substring(str.lastIndexOf("."));
        return soundsDirectory + File.separator + projectResourceBean.resName + substring;
    }

    private void playSound(Uri uri) {
        soundUri = uri;
        try {
            if (nowPlayingPlayer != null) {
                if (nowPlayingProgressUpdater != null) {
                    nowPlayingProgressUpdater.cancel();
                }
                if (nowPlayingPlayer.isPlaying()) {
                    nowPlayingPlayer.stop();
                }
            }
            nowPlayingPlayer = new MediaPlayer();
            nowPlayingPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            nowPlayingPlayer.setOnPreparedListener(mp -> {
                playPause.setImageResource(R.drawable.ic_mtrl_circle_pause);
                playPause.setEnabled(true);
                nowPlayingProgressBar.setMax(mp.getDuration() / 100);
                nowPlayingProgressBar.setProgress(0);

                int duration = mp.getDuration() / 1000;
                nowPlayingTotalDuration.setText(String.format("%d:%02d", duration / 60, duration % 60));

                nowPlayingFilename.setText(editingSound ? soundUri.getLastPathSegment() : getFilenameOfPickedFile(soundUri));

                mp.start();
                startNowPlayingProgressUpdater();
            });
            nowPlayingPlayer.setOnCompletionListener(mp -> {
                timer.cancel();
                playPause.setImageResource(R.drawable.ic_mtrl_circle_play);
                nowPlayingProgressBar.setProgress(0);
                nowPlayingProgress.setText("0:00");
            });
            nowPlayingPlayer.setDataSource(this, uri);
            nowPlayingPlayer.prepare();
            isSoundPlayable = true;
            setAlbumCover();
            nowPlayingContainer.setVisibility(View.VISIBLE);
            guide.setVisibility(View.GONE);
            if (soundName.getText() == null || soundName.getText().length() <= 0) {
                soundName.setText(FileUtil.getFileNameNoExtension(getFilenameOfPickedFile(soundUri)));
            }
        } catch (Exception e) {
            isSoundPlayable = false;
            nowPlayingContainer.setVisibility(View.GONE);
            guide.setVisibility(View.VISIBLE);
            e.printStackTrace();
        }
    }

    private void setAlbumCover() throws IOException {
        MediaMetadataRetriever mediaMetadataRetriever = new MediaMetadataRetriever();
        try {
            if (editingSound) {
                mediaMetadataRetriever.setDataSource(soundUri.getPath());
            } else {
                mediaMetadataRetriever.setDataSource(getContentResolver().openFileDescriptor(soundUri, "r").getFileDescriptor());
            }
            if (mediaMetadataRetriever.getEmbeddedPicture() != null) {
                Glide.with(this).load(mediaMetadataRetriever.getEmbeddedPicture()).centerCrop().into(albumCover);
            } else {
                Glide.with(this).load(R.drawable.default_album_art_200dp).centerCrop().into(albumCover);
            }
        } catch (IllegalArgumentException e) {
            Glide.with(this).load(R.drawable.default_album_art_200dp).centerCrop().into(albumCover);
        }
        mediaMetadataRetriever.release();
    }

    private boolean isSoundValid(WB wb) {
        if (!wb.b()) {
            return false;
        }
        if (isSoundPlayable && soundUri != null) {
            return true;
        }
        selectFile.startAnimation(AnimationUtils.loadAnimation(this, R.anim.ani_1));
        return false;
    }

    private String getFilenameOfPickedFile(Uri input) {
        Optional<String> displayName = SketchwareUtil.getSafDocumentDisplayName(input);

        //noinspection SimplifyOptionalCallChains
        if (!displayName.isPresent()) return "Unknown filename";
        String name = displayName.get();

        if (name.contains(".")) {
            // Seems like that display name is a filename
            return name;
        } else {
            Optional<String> optionalFilenameExtension = SketchwareUtil.doSingleStringContentQuery(input, MediaStore.MediaColumns.MIME_TYPE);
            String filenameExtension;
            if (optionalFilenameExtension.isPresent()) {
                filenameExtension = optionalFilenameExtension.get().split("/")[1];
            } else {
                // Failed to find out filename extension :/
                filenameExtension = "";
            }

            return name + '.' + filenameExtension;
        }
    }
}
