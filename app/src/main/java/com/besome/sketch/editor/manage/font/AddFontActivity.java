package com.besome.sketch.editor.manage.font;

import static mod.hey.studios.util.Helper.addBasicTextChangedListener;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import com.besome.sketch.beans.ProjectResourceBean;
import com.besome.sketch.lib.base.BaseDialogActivity;

import a.a.a.Np;
import a.a.a.bB;
import a.a.a.mB;
import a.a.a.uq;
import a.a.a.yy;
import mod.hey.studios.util.Helper;
import mod.jbk.util.LogUtil;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageFontAddBinding;
import pro.sketchware.lib.validator.FontNameValidator;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class AddFontActivity extends BaseDialogActivity implements View.OnClickListener {

    private static final int REQUEST_CODE_FONT_PICKER = 229;

    private Uri fontUri = null;
    private boolean validFontPicked;
    private boolean fromCollectionPage;
    private String sc_id;
    private String dirPath;
    private FontNameValidator fontNameValidator;
    private ProjectResourceBean editingResource;

    private ManageFontAddBinding binding;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ManageFontAddBinding.inflate(getLayoutInflater());
        e(Helper.getResString(R.string.design_manager_font_title_add_font));
        d(Helper.getResString(R.string.common_word_save));
        b(Helper.getResString(R.string.common_word_cancel));
        setContentView(binding.getRoot());

        Intent intent = getIntent();
        sc_id = intent.getStringExtra("sc_id");
        dirPath = intent.getStringExtra("dir_path");
        if (intent.getBooleanExtra("add_to_collection", false)) {
            fromCollectionPage = true;
            binding.addToCollectionCheckbox.setChecked(true);
            binding.addToCollectionCheckbox.setEnabled(false);
        }
        binding.selectFile.setOnClickListener(this);
        binding.clearInput.setOnClickListener(v -> binding.edInput.setText(""));
        r.setOnClickListener(this);
        s.setOnClickListener(this);

        fontNameValidator = new FontNameValidator(this, binding.tiInput, uq.b, intent.getStringArrayListExtra("font_names"));
        if (intent.getIntExtra("request_code", -1) == 272) {
            e(Helper.getResString(R.string.design_manager_font_title_edit_font));
            editingResource = intent.getParcelableExtra("resource_bean");
            binding.edInput.setText(editingResource.resName);
            binding.addToCollectionCheckbox.setEnabled(false);
            loadEditingFont(editingResource);
        }
        addBasicTextChangedListener(binding.edInput, str -> {
            binding.buttonsHolder.animate().translationY(binding.tiInput.getError() != null ? 40 : 0);
            binding.clearInput.setVisibility(str.isEmpty() ? View.GONE : View.VISIBLE);
        });
        binding.selectFile.setOnClickListener(view -> {
            if (!mB.a()) {
                Intent intent1 = new Intent(Intent.ACTION_GET_CONTENT);
                intent1.setType("*/*");
                startActivityForResult(Intent.createChooser(intent1, Helper.getResString(R.string.common_word_choose)), REQUEST_CODE_FONT_PICKER);
            }
        });
    }

    private void loadEditingFont(ProjectResourceBean resource) {
        if (resource == null) return;
        String path;
        if (resource.isNew) {
            path = resource.resFullName;
        } else {
            path = (dirPath == null ? "" : dirPath + File.separator) + resource.resFullName;
            File file = new File(path);
            if (!file.isFile()) {
                int dot = resource.resFullName == null ? -1 : resource.resFullName.lastIndexOf('.');
                String extension = dot >= 0 ? resource.resFullName.substring(dot) : ".ttf";
                path = (dirPath == null ? "" : dirPath + File.separator) + resource.resName + extension;
            }
        }
        File file = new File(path);
        if (!file.isFile()) {
            SketchwareUtil.toastError("The existing font file could not be found.");
            return;
        }
        try {
            Typeface typeface = Typeface.createFromFile(file);
            fontUri = Uri.fromFile(file);
            validFontPicked = true;
            binding.fontPreviewView.setVisibility(View.VISIBLE);
            binding.fontPreviewTxt.setTypeface(typeface);
        } catch (Exception error) {
            validFontPicked = false;
            binding.fontPreviewView.setVisibility(View.GONE);
            SketchwareUtil.toastError("Could not load the existing font: " + error.getMessage());
        }
    }

    private void saveFont() {
        if (isFontValid(fontNameValidator)) {
            String fontName = Helper.getText(binding.edInput).trim();
            String pickedFontFilePath = fontUri.getPath();
            if (editingResource != null) {
                try {
                    File source = new File(pickedFontFilePath);
                    String sourceName = source.getName();
                    int extensionStart = sourceName.lastIndexOf('.');
                    String extension = extensionStart >= 0 ? sourceName.substring(extensionStart) : ".ttf";
                    File temporary = File.createTempFile("font_edit_", extension, getCacheDir());
                    try (FileInputStream input = new FileInputStream(source);
                         FileOutputStream output = new FileOutputStream(temporary)) {
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        output.flush();
                    }
                    pickedFontFilePath = temporary.getAbsolutePath();
                } catch (IOException error) {
                    SketchwareUtil.toastError("Could not prepare the edited font: " + error.getMessage());
                    return;
                }
            }
            ProjectResourceBean resourceBean = new ProjectResourceBean(ProjectResourceBean.PROJECT_RES_TYPE_FILE, fontName, pickedFontFilePath);
            resourceBean.savedPos = 1;
            resourceBean.isNew = true;

            if (binding.addToCollectionCheckbox.isChecked()) {
                try {
                    Np.g().a(sc_id, resourceBean);
                } catch (Exception e) {
                    Log.e("AddFontActivity", "Failed to add font to collection", e);

                    if (e instanceof yy) {
                        switch (e.getMessage()) {
                            case "duplicate_name" ->
                                    bB.b(this, Helper.getResString(R.string.collection_duplicated_name), Toast.LENGTH_LONG).show();
                            case "file_no_exist" ->
                                    bB.b(this, Helper.getResString(R.string.collection_no_exist_file), Toast.LENGTH_LONG).show();
                            case "fail_to_copy" ->
                                    bB.b(this, Helper.getResString(R.string.collection_failed_to_copy), Toast.LENGTH_LONG).show();
                            default -> {
                            }
                        }
                    } else {
                        throw e;
                    }
                }
            }
            if (!fromCollectionPage) {
                Intent intent = new Intent();
                intent.putExtra("resource_bean", resourceBean);
                setResult(RESULT_OK, intent);
            }
            finish();
        } else {
            bB.b(this, Helper.getResString(R.string.design_manager_message_no_font_selected), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_FONT_PICKER && resultCode == RESULT_OK) {
            Uri intentData = data.getData();


            String filenameExtension = FileUtil.getFileExtension(SketchwareUtil.getSafDocumentDisplayName(intentData).orElse(".ttf"));
            SketchwareUtil.copySafDocumentToTempFile(intentData, this, filenameExtension, tempFontFile -> {
                fontUri = Uri.fromFile(tempFontFile);
                try {
                    Typeface typeface = Typeface.createFromFile(tempFontFile);
                    if (typeface.equals(Typeface.DEFAULT)) {
                        SketchwareUtil.toastError("Warning: Font doesn't seem to be valid");
                        return;
                    }
                    validFontPicked = true;
                    String extractedFontName = SketchwareUtil.getSafDocumentDisplayName(intentData).orElse("invalid.tff").toLowerCase();
                    extractedFontName = extractedFontName.replaceAll("^[a-z0-9]", "").replace("ttf", "");

                    binding.edInput.requestFocus();
                    binding.fontPreviewView.setVisibility(View.VISIBLE);
                    binding.fontPreviewTxt.setTypeface(typeface);
                    if (editingResource == null || Helper.getText(binding.edInput).isEmpty()) {
                        binding.edInput.setText(extractedFontName);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    validFontPicked = false;
                    binding.fontPreviewView.setVisibility(View.GONE);
                    SketchwareUtil.toast("Couldn't load font: " + e.getMessage());
                    LogUtil.e("AddFontActivity", "Failed to load font", e);
                }
            }, e -> {
                SketchwareUtil.toastError("Error while loading font: " + e.getMessage());
                e.printStackTrace();
                LogUtil.e("AddFontActivity", "Failed to load font", e);
            });
        }
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.common_dialog_cancel_button) {
            finish();
        } else if (id == R.id.common_dialog_ok_button) {
            saveFont();
        }
    }

    private boolean isFontValid(FontNameValidator wb) {
        if (wb != null && !wb.b()) {
            return false;
        }
        return validFontPicked && fontUri != null;
    }
}
