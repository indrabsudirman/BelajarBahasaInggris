package id.indrasudirman.belajarbahasainggris;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Html;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.karumi.dexter.Dexter;
import com.karumi.dexter.MultiplePermissionsReport;
import com.karumi.dexter.PermissionToken;
import com.karumi.dexter.listener.PermissionRequest;
import com.karumi.dexter.listener.multi.MultiplePermissionsListener;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import id.indrasudirman.belajarbahasainggris.databinding.ActivityAccountBinding;
import id.indrasudirman.belajarbahasainggris.model.User;
import id.indrasudirman.belajarbahasainggris.sqlite.SQLiteHelper;


public class AccountActivity extends AppCompatActivity {

    public static final int REQUEST_IMAGE = 100;
    private static final String TAG = AccountActivity.class.getSimpleName();
    private static final String SHARED_PREF_NAME = "sharedPrefLogin";
    private static final String KEY_EMAIL = "email";
    String userEmail;
    
    private ActivityAccountBinding binding;
    
    private AppCompatTextView[] checkScore = new AppCompatTextView[16];
    private String[] id;
    private String pathImage;
    private User user;
    private SQLiteHelper sqLiteHelper;
    private SharedPreferences sharedPreferences;

    private boolean doubleBackToExitPressedOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAccountBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupBackPressedHandler();

        //Initialize and assign variable
        user = new User();
        sqLiteHelper = new SQLiteHelper(this);

        //Start initialize and assign variable for AppCompatTextView
        int temp;
        id = new String[]{"simplePastTense", "simplePresentTense", "simpleFutureTense", "simplePastFutureTense", "pastContinuousTense", "presentContinuousTense", "futureContinuousTense", "pastFutureContinuousTense", "pastPerfectTense", "presentPerfectTense", "futurePerfectTense", "pastFuturePerfectTense", "pastPerfectContinuousTense", "presentPerfectContinuousTense", "futurePerfectContinuousTense", "pastFuturePerfectContinuousTense"};

        for (int i = 0; i < id.length; i++) {
            temp = getResources().getIdentifier(id[i], "id", getPackageName());
            // Since these are in a NestedScrollView/Included layout, we access them via binding
            // Note: Direct access via getResources().getIdentifier is still fine for arrays, 
            // but we need to find them in the root view.
            checkScore[i] = findViewById(temp);
        }
        
        sharedPreferences = getSharedPreferences(SHARED_PREF_NAME, MODE_PRIVATE);
        userEmail = (sharedPreferences.getString(KEY_EMAIL, "").trim());

        String userName = sqLiteHelper.getUserName(userEmail);
        binding.includedProfile.profileUserName.setText(userName);
        binding.includedProfile.profileEmail.setText(userEmail);

        //get User Score from Database
        String userScoreDB = sqLiteHelper.getUserScore(userEmail);
        binding.includedProfile.userScore.setText(userScoreDB);

        binding.includedProfile.changeImage.setOnClickListener(view -> {
            changeImageClicked();
        });

        //Load image from database if exist, or load image default is not exist in database
        loadProfileDefault();

        // Clearing older images from cache directory
        ChangeImageProfileActivity.clearCache(this);

        //Set Recycler View Learn English as default
        binding.bottomNav.setSelectedItemId(R.id.user_account);

        //Perform item selectListener
        binding.bottomNav.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.main_learn) {
                startActivity(new Intent(getApplicationContext(), MainMenu.class));
                overridePendingTransition(0, 0);
                return true;
            } else if (itemId == R.id.user_account) {
                return true;
            }
            return false;
        });



        //Set checklist green, if tense has passed
        int score = Integer.parseInt(userScoreDB);
        for (int i = 0; i < score; i++) {
            if (checkScore[i] != null) {
                checkScore[i].setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_round_check_success, 0);
            }
        }
    }

    /**
     * Predictive back (default untuk targetSdk 36) tidak lagi memanggil onBackPressed(),
     * jadi intercept tombol back pakai OnBackPressedCallback.
     */
    private void setupBackPressedHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (doubleBackToExitPressedOnce) {
                    Intent homeIntent = new Intent(Intent.ACTION_MAIN);
                    homeIntent.addCategory(Intent.CATEGORY_HOME);
                    homeIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(homeIntent);
                    return;
                }
                doubleBackToExitPressedOnce = true;
                Toast.makeText(getApplicationContext(), "Tekan sekali lagi untuk keluar", Toast.LENGTH_SHORT).show();

                new Handler(Looper.getMainLooper()).postDelayed(() -> doubleBackToExitPressedOnce = false, 2000);
            }
        });
    }



    private void loadProfile(String url) {
        Log.d(TAG, " image cache path :" + url);
        Glide.with(this).load(url)
                .into(binding.includedProfile.imageViewUser);
        binding.includedProfile.imageViewUser.setColorFilter(ContextCompat.getColor(this, android.R.color.transparent));
    }

    private void loadProfileDefault() {
        String profileEmailS = binding.includedProfile.profileEmail.getText().toString();

        if (sqLiteHelper.imagePathAlready(profileEmailS) != null) {
            String filename = sqLiteHelper.imagePathAlready(profileEmailS);
            Log.d(TAG, "Image name dari database, adalah : " + filename);

            Uri imageUri = findSavedProfileImage(filename);
            if (imageUri != null) {
                Glide.with(this).load(imageUri).into(binding.includedProfile.imageViewUser);
            } else {
                Glide.with(this).load(R.drawable.icon_no_photo).into(binding.includedProfile.imageViewUser);
            }
        } else {
            Glide.with(this).load(R.drawable.icon_no_photo).into(binding.includedProfile.imageViewUser);
        }
        binding.includedProfile.imageViewUser.setColorFilter(ContextCompat.getColor(this, android.R.color.transparent));
    }

    /**
     * Cari file foto profil yang sudah disimpan di galeri.
     * Sejak Android 10 (scoped storage) file tidak boleh diakses lewat path langsung,
     * jadi harus di-query lewat MediaStore dan dikembalikan sebagai content Uri.
     */
    @Nullable
    private Uri findSavedProfileImage(String filename) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String[] projection = {MediaStore.Images.Media._ID};
            String selection = MediaStore.Images.Media.DISPLAY_NAME + "=? AND "
                    + MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
            String[] selectionArgs = {filename, "Pictures/" + getString(R.string.app_name) + "%"};
            try (Cursor cursor = getContentResolver().query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                if (cursor != null && cursor.moveToFirst()) {
                    long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                    return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                }
            }
            return null;
        }

        File file = new File(Environment.getExternalStorageDirectory(),
                getString(R.string.app_name) + File.separator + filename);
        return file.exists() ? Uri.fromFile(file) : null;
    }

    /**
     * WRITE_EXTERNAL_STORAGE hanya bisa diminta sampai API 28. Mulai API 29
     * foto disimpan lewat MediaStore (scoped storage) sehingga cukup CAMERA.
     */
    private String[] imagePickerPermissions() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            return new String[]{Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE};
        }
        return new String[]{Manifest.permission.CAMERA};
    }

    void changeImageClicked() {
        Dexter.withActivity(this)
                .withPermissions(imagePickerPermissions())
                .withListener(new MultiplePermissionsListener() {
                    @Override
                    public void onPermissionsChecked(MultiplePermissionsReport report) {
                        if (report.areAllPermissionsGranted()) {
                            showImagePickerOption();
                        }
                        if (report.isAnyPermissionPermanentlyDenied()) {
                            showSettingDialog();
                        }
                    }

                    @Override
                    public void onPermissionRationaleShouldBeShown(List<PermissionRequest> permissions, PermissionToken token) {
                        token.continuePermissionRequest();
                    }
                }).check();
    }

    private void showImagePickerOption() {
        ChangeImageProfileActivity.showImagePickerOption(this, new ChangeImageProfileActivity.PickerOptionListener() {
            @Override
            public void onTakeCameraSelected() {
                launchCameraIntent();
            }

            @Override
            public void onChooseGallerySelected() {
                launchGalleryIntent();
            }
        });
    }

    private void launchCameraIntent() {
        Intent intent = new Intent(AccountActivity.this, ChangeImageProfileActivity.class);
        intent.putExtra(ChangeImageProfileActivity.INTENT_IMAGE_PICKER_OPTION, ChangeImageProfileActivity.REQUEST_IMAGE_CAPTURE);
        intent.putExtra(ChangeImageProfileActivity.INTENT_LOCK_ASPECT_RATIO, true);
        intent.putExtra(ChangeImageProfileActivity.INTENT_ASPECT_RATIO_X, 1);
        intent.putExtra(ChangeImageProfileActivity.INTENT_ASPECT_RATIO_Y, 1);
        intent.putExtra(ChangeImageProfileActivity.INTENT_SET_BITMAP_MAX_WIDTH_HEIGHT, true);
        intent.putExtra(ChangeImageProfileActivity.INTENT_BITMAP_MAX_WIDTH, 1000);
        intent.putExtra(ChangeImageProfileActivity.INTENT_BITMAP_MAX_HEIGHT, 1000);
        startActivityForResult(intent, REQUEST_IMAGE);
    }

    private void launchGalleryIntent() {
        Intent intent = new Intent(AccountActivity.this, ChangeImageProfileActivity.class);
        intent.putExtra(ChangeImageProfileActivity.INTENT_IMAGE_PICKER_OPTION, ChangeImageProfileActivity.REQUEST_GALLERY_IMAGE);
        intent.putExtra(ChangeImageProfileActivity.INTENT_LOCK_ASPECT_RATIO, true);
        intent.putExtra(ChangeImageProfileActivity.INTENT_ASPECT_RATIO_X, 1);
        intent.putExtra(ChangeImageProfileActivity.INTENT_ASPECT_RATIO_Y, 1);
        startActivityForResult(intent, REQUEST_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMAGE) {
            if (resultCode == Activity.RESULT_OK) {
                Uri uri = data.getParcelableExtra("path");
                try {
                    Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), uri);
                    saveImageToGallery(bitmap);
                    loadProfile(uri.toString());
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            String s = this.pathImage;
            String profileEmailS = binding.includedProfile.profileEmail.getText().toString();
            user.setEmail(profileEmailS);
            sqLiteHelper.updateUserImage(profileEmailS, s);
        }
    }

    private void saveImageToGallery(Bitmap bitmap) {
        if (Build.VERSION.SDK_INT >= 29) {
            @SuppressLint("SimpleDateFormat") String title = "profile" + new SimpleDateFormat("yyyyMMddHHmmss'.png'").format(new Date());
            ContentValues values = contentValues();
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/" + getString(R.string.app_name));
            values.put(MediaStore.Images.Media.IS_PENDING, true);
            values.put(MediaStore.Images.Media.DISPLAY_NAME, title);
            this.pathImage = title;
            user.setImageName(title);
            Uri uri = this.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try {
                    saveImageToStream(bitmap, this.getContentResolver().openOutputStream(uri));
                    values.put(MediaStore.Images.Media.IS_PENDING, false);
                    this.getContentResolver().update(uri, values, null, null);
                } catch (FileNotFoundException e) {
                    e.printStackTrace();
                }
            }
        } else {
            File directory = new File(Environment.getExternalStorageDirectory().toString() + '/' + getString(R.string.app_name));
            if (!directory.exists()) {
                directory.mkdirs();
            }
            @SuppressLint("SimpleDateFormat")
            String fileName = "profile" + new SimpleDateFormat("yyyyMMddHHmmss'.png'").format(new Date());
            File file = new File(directory, fileName);
            try {
                saveImageToStream(bitmap, new FileOutputStream(file));
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DATA, file.getAbsolutePath());
                this.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
            this.pathImage = fileName;
            user.setImageName(fileName);
        }
    }

    private ContentValues contentValues() {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis());
        }
        return values;
    }

    private void saveImageToStream(Bitmap bitmap, OutputStream outputStream) {
        if (outputStream != null) {
            try {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream);
                outputStream.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void showSettingDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(AccountActivity.this);
        builder.setTitle(getString(R.string.dialog_permission_title));
        builder.setMessage(getString(R.string.dialog_permission_message));
        builder.setPositiveButton(getString(R.string.go_to_settings), (dialog, which) -> {
            dialog.cancel();
            openSettings();
        });
        builder.setNegativeButton(getString(android.R.string.cancel), (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void openSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        Uri uri = Uri.fromParts("package", getPackageName(), null);
        intent.setData(uri);
        startActivityForResult(intent, 101);
    }

    public void setToolbar(@Nullable String title) {
        setSupportActionBar(binding.toolbar);
        binding.collapsingToolbarLayout.setTitle(title);
    }

    private void initCollapsingToolbar() {
        binding.collapsingToolbarLayout.setTitle(" ");
        binding.appBarLayout.setExpanded(true);

        binding.appBarLayout.addOnOffsetChangedListener(new AppBarLayout.OnOffsetChangedListener() {
            boolean isShow = false;
            int scrollRange = -1;

            @Override
            public void onOffsetChanged(AppBarLayout appBarLayout, int verticalOffset) {
                if (scrollRange == -1) {
                    scrollRange = appBarLayout.getTotalScrollRange();
                }
                if (scrollRange + verticalOffset == 0) {
                    binding.collapsingToolbarLayout.setTitle(Html.fromHtml("<font color='#FFFFFF'>" + " User details" + "</font>"));
                    isShow = true;
                } else if (isShow) {
                    binding.collapsingToolbarLayout.setTitle(" ");
                    isShow = false;
                }
            }
        });
    }


}
