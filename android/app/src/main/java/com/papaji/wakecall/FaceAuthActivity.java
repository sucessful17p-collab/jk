package com.papaji.wakecall;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.Image;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;

import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.activity.ComponentActivity;
import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;

import com.google.android.gms.tasks.Tasks;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** On-device face enrollment and 1:1 verification for the wake-up call. */
public final class FaceAuthActivity extends ComponentActivity {
    public static final String EXTRA_MODE = "face_mode";
    public static final int MODE_ENROLL = 1;
    public static final int MODE_VERIFY = 2;
    private static final int CAMERA_PERMISSION = 87;
    private static final int VECTOR_SIZE = 256;
    private static final int ENROLL_SAMPLES = 5;
    private static final int VERIFY_SAMPLES = 3;
    private static final float MATCH_THRESHOLD = 0.30f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService cameraExecutor = Executors.newSingleThreadExecutor();
    private final float[] sum = new float[VECTOR_SIZE];
    private int mode, sampleCount;
    private boolean captureInProgress, closing;
    private float[] enrolled;
    private ProcessCameraProvider cameraProvider;
    private ImageCapture imageCapture;
    private FaceDetector faceDetector;
    private Interpreter interpreter;
    private PreviewView previewView;
    private TextView status;

    private final Runnable captureFrame = new Runnable() {
        @Override public void run() {
            if (closing || captureInProgress) return;
            if (imageCapture == null) { handler.postDelayed(this, 500); return; }
            captureInProgress = true;
            File photo = new File(getCacheDir(), "face-frame-" + System.nanoTime() + ".jpg");
            ImageCapture.OutputFileOptions output = new ImageCapture.OutputFileOptions.Builder(photo).build();
            imageCapture.takePicture(output, cameraExecutor, new ImageCapture.OnImageSavedCallback() {
                @Override public void onImageSaved(ImageCapture.OutputFileResults result) { processPhoto(photo); }
                @Override public void onError(ImageCaptureException error) {
                    photo.delete(); captureInProgress = false;
                    showStatus("Camera capture failed. Keep the lens clear and try again.");
                    if (!closing) handler.postDelayed(captureFrame, 500);
                }
            });
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_VERIFY);
        if (mode == MODE_VERIFY) {
            enrolled = FaceStore.load(this);
            if (enrolled == null) { showMissingFace(); return; }
        }
        buildUi();
        try { loadModels(); }
        catch (Exception e) { showStatus("Face matcher could not start. Reinstall the app and try again."); return; }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
        } else startCamera();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setPadding(20, 22, 20, 18); root.setBackgroundColor(Color.rgb(18,19,25));
        TextView title = text(mode == MODE_ENROLL ? "Enroll your face" : "Verify your face", 24, Color.WHITE); title.setTypeface(null, 1); root.addView(title);
        status = text(mode == MODE_ENROLL ? "Look straight at the camera in good light." : "Look at the camera. Matching runs on this phone.", 14, Color.rgb(193,193,205));
        status.setPadding(14, 8, 14, 15); root.addView(status);
        previewView = new PreviewView(this); previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE); previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(previewView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        Button cancel = new Button(this); cancel.setText("Cancel"); cancel.setAllCaps(false); cancel.setTextColor(Color.WHITE); cancel.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(57,58,68)));
        root.addView(cancel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 58)); cancel.setOnClickListener(v -> finish());
        setContentView(root);
    }

    private TextView text(String value, int size, int color) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setPadding(8,8,8,8); return t; }

    private void showMissingFace() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setPadding(30,30,30,30); root.setBackgroundColor(Color.rgb(18,19,25));
        TextView message = text("Enroll your face on the alarm screen first.", 18, Color.WHITE); root.addView(message);
        Button back = new Button(this); back.setText("Back"); back.setAllCaps(false); root.addView(back); back.setOnClickListener(v -> finish()); setContentView(root);
    }

    private void loadModels() throws Exception {
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.10f)
                .build();
        faceDetector = FaceDetection.getClient(options);
        byte[] modelBytes;
        try (InputStream in = getAssets().open("intel0095_float32.tflite"); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[32768]; int n; while ((n = in.read(chunk)) > 0) out.write(chunk, 0, n); modelBytes = out.toByteArray();
        }
        ByteBuffer model = ByteBuffer.allocateDirect(modelBytes.length).order(ByteOrder.nativeOrder()); model.put(modelBytes); model.rewind();
        interpreter = new Interpreter(model, new Interpreter.Options().setNumThreads(2));
        int[] shape = interpreter.getInputTensor(0).shape();
        if (shape.length != 4 || shape[1] != 128 || shape[2] != 128 || shape[3] != 3) throw new IllegalStateException("Unexpected face model input");
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                Preview preview = new Preview.Builder().build(); preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).setTargetResolution(new Size(640,480)).build();
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, imageCapture);
                showStatus(mode == MODE_ENROLL ? "Hold still. Saving face sample 1 of 5…" : "Look straight at the camera. Checking your face…");
                handler.postDelayed(captureFrame, 850);
            } catch (Exception e) { showStatus("Could not open the front camera. Check camera permission and try again."); }
        }, ContextCompat.getMainExecutor(this));
    }

    private void processPhoto(File file) {
        Bitmap bitmap = null;
        try {
            bitmap = readOrientedBitmap(file);
            if (bitmap == null) throw new IllegalStateException("Photo was empty");
            List<Face> faces = Tasks.await(faceDetector.process(InputImage.fromBitmap(bitmap, 0)));
            if (faces.size() != 1) {
                showStatus(faces.isEmpty() ? "No face found. Move closer and improve the lighting." : "Only one face should be in the camera view.");
            } else {
                float[] embedding = makeEmbedding(bitmap, faces.get(0).getBoundingBox());
                if (mode == MODE_ENROLL) recordEnrollmentSample(embedding);
                else recordVerificationSample(embedding);
            }
        } catch (Exception e) {
            showStatus("Face image was unclear. Face the camera in steady light.");
        } finally {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            file.delete(); captureInProgress = false;
            if (!closing) handler.postDelayed(captureFrame, 450);
        }
    }

    private Bitmap readOrientedBitmap(File file) throws Exception {
        Bitmap source = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (source == null) return null;
        ExifInterface exif = new ExifInterface(file.getAbsolutePath());
        int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        Matrix matrix = new Matrix();
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) matrix.preScale(-1, 1);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) matrix.preScale(1, -1);
        if (matrix.isIdentity()) return source;
        Bitmap rotated = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
        source.recycle(); return rotated;
    }

    private float[] makeEmbedding(Bitmap bitmap, Rect box) {
        float px = box.width() * 0.18f, py = box.height() * 0.18f;
        int left = Math.max(0, (int)(box.left - px)), right = Math.min(bitmap.getWidth(), (int)(box.right + px));
        int top = Math.max(0, (int)(box.top - py)), bottom = Math.min(bitmap.getHeight(), (int)(box.bottom + py));
        int side = Math.min(Math.min(bitmap.getWidth(), bitmap.getHeight()), Math.max(right-left, bottom-top));
        int cx = (left + right) / 2, cy = (top + bottom) / 2;
        left = Math.max(0, Math.min(bitmap.getWidth()-side, cx-side/2));
        top = Math.max(0, Math.min(bitmap.getHeight()-side, cy-side/2));
        Bitmap square = Bitmap.createBitmap(bitmap, left, top, side, side);
        Bitmap resized = Bitmap.createScaledBitmap(square, 128, 128, true);
        if (square != bitmap) square.recycle();
        int[] pixels = new int[128*128]; resized.getPixels(pixels,0,128,0,0,128,128); resized.recycle();
        float[][][][] input = new float[1][128][128][3]; int i=0;
        for (int y=0;y<128;y++) for (int x=0;x<128;x++) { int p=pixels[i++]; input[0][y][x][0]=(((p>>16)&255)/127.5f)-1f; input[0][y][x][1]=(((p>>8)&255)/127.5f)-1f; input[0][y][x][2]=((p&255)/127.5f)-1f; }
        float[][] output = new float[1][VECTOR_SIZE]; interpreter.run(input, output);
        float[] result=output[0]; normalize(result); return result;
    }

    private void recordEnrollmentSample(float[] embedding) {
        for(int i=0;i<VECTOR_SIZE;i++) sum[i]+=embedding[i];
        sampleCount++;
        if(sampleCount<ENROLL_SAMPLES){showStatus("Hold still and turn slightly. Face sample "+(sampleCount+1)+" of "+ENROLL_SAMPLES+"…");return;}
        normalize(sum);
        try { FaceStore.save(this,sum); Intent data=new Intent().putExtra(MainActivity.EXTRA_ENABLE_AFTER_ENROLL,getIntent().getBooleanExtra(MainActivity.EXTRA_ENABLE_AFTER_ENROLL,false));setResult(RESULT_OK,data);closing=true;showStatus("Face enrolled on this phone.");handler.postDelayed(this::finish,550); }
        catch(Exception e){showStatus("Could not save the encrypted face template. Try again.");sampleCount=0;java.util.Arrays.fill(sum,0);}
    }

    private void recordVerificationSample(float[] embedding) {
        for(int i=0;i<VECTOR_SIZE;i++) sum[i]+=embedding[i];
        sampleCount++;
        if(sampleCount<VERIFY_SAMPLES){showStatus("Face found. Checking match… "+sampleCount+" of "+VERIFY_SAMPLES);return;}
        normalize(sum); double similarity=dot(sum,enrolled);
        if(similarity>=MATCH_THRESHOLD){setResult(RESULT_OK);closing=true;showStatus("Face verified.");handler.postDelayed(this::finish,350);}
        else {sampleCount=0;java.util.Arrays.fill(sum,0);showStatus(String.format(Locale.US,"Face did not match (%.0f%%). Move closer or re-enroll in brighter light.",Math.max(0,similarity)*100));}
    }

    private static void normalize(float[] v){double n=0;for(float x:v)n+=x*x;if(n==0)return;float scale=(float)(1/Math.sqrt(n));for(int i=0;i<v.length;i++)v[i]*=scale;}
    private static double dot(float[] a,float[] b){double d=0;for(int i=0;i<Math.min(a.length,b.length);i++)d+=a[i]*b[i];return d;}
    private void showStatus(String message){runOnUiThread(()->{if(status!=null&&!closing)status.setText(message);});}

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==CAMERA_PERMISSION){if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)startCamera();else showStatus("Camera permission is needed to enroll or verify your face.");}}
    @Override protected void onDestroy(){closing=true;handler.removeCallbacksAndMessages(null);if(cameraProvider!=null)cameraProvider.unbindAll();if(faceDetector!=null)faceDetector.close();if(interpreter!=null)interpreter.close();cameraExecutor.shutdownNow();super.onDestroy();}
}
