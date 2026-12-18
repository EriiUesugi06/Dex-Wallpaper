package vn.openmotion.wallpaper;

import android.app.WallpaperManager;
import android.app.Activity; import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK = 61;
    private static final int BG = 0xff101721, CARD = 0xff1c2938, MINT = 0xff86e5ca, TEXT = 0xffecf5fa, MUTED = 0xffa8bacc;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private VideoView preview;
    private TextView status, displayInfo, selected, diagnostics;
    private Button pick, apply, capture; private ShizukuSetup setup; private TextView shizukuState;
    private boolean busy; private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p,k) -> { if(k.startsWith("engine_")) runOnUiThread(this::updateDisplays); };
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) { updateDisplays(); }
        public void onDisplayRemoved(int id) { updateDisplays(); }
        public void onDisplayChanged(int id) { updateDisplays(); }
    };
    static File media(Context context) { return new File(context.getFilesDir(), "motion.mp4"); }
    static SharedPreferences settings(Context context) { return context.getSharedPreferences("motion_settings", MODE_PRIVATE); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = settings(this); setup=new ShizukuSetup(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(22), dp(22), dp(24));
        scroll.addView(page);
        setContentView(scroll);
        TextView brand = label("OPENMOTION  /  DEX",12,MINT,true);
        page.addView(brand);
        page.addView(label("DeX video wallpaper",29,TEXT,true));
        page.addView(label("Dedicated external desktop wallpaper",15,MUTED,false));
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(box(0xff070e16,18));
        frame.setClipToOutline(true);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1,dp(230)); fp.topMargin=dp(22); page.addView(frame,fp);
        preview = new VideoView(this);
        frame.addView(preview,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        selected = label("Choose a video to preview",14,TEXT,true);
        selected.setGravity(Gravity.CENTER);
        frame.addView(selected,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        status=label("",14,MUTED,false); add(page,status,8);
        pick=button("Choose video", true); add(page,pick,16);
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("video/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(i,PICK); } catch (Exception e) { toast("No video picker found."); }
        });
        apply=button("Apply to DeX via Shizuku", true); add(page,apply,8);
        apply.setOnClickListener(v -> applyWallpaper()); shizukuState=label("",13,MUTED,false); add(page,shizukuState,6); setup.setStatusListener(message->shizukuState.setText(message));
        capture=button("Save video frame to Gallery",false); add(page,capture,8);
        capture.setOnClickListener(v -> saveFrame());

        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL); info.setPadding(dp(16),dp(16),dp(16),dp(16)); info.setBackground(box(CARD,16));
        add(page,info,22);
        info.addView(label("DeX connection",18,TEXT,true));
        displayInfo = label("",14,MINT,false); add(info,displayInfo,8); diagnostics=label("",13,TEXT,false);diagnostics.setTextIsSelectable(true);add(info,diagnostics,10);
        TextView explanation=label("Start Shizuku in wireless debugging mode, select a video and tap Apply to DeX. Grant OpenMotion permission when prompted. The phone home and lock wallpapers are not targeted. You can reapply if Samsung resets the external wallpaper.",14,MUTED,false);
        explanation.setLineSpacing(dp(3),1); add(info,explanation,8);
        add(page,label("Offline • No account • No root",12,MUTED,false),18);
        updateState(); updateDisplays();
    }
    int dp(float size){ return Math.round(size*getResources().getDisplayMetrics().density); }
    GradientDrawable box(int color,int radius){ GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    TextView label(String value,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t; }
    Button button(String text,boolean primary){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(primary?BG:TEXT);b.setBackground(box(primary?MINT:CARD,12));b.setMinHeight(dp(52));b.setPadding(dp(12),dp(12),dp(12),dp(12));return b;
    }
    void add(LinearLayout p,View v,int gap){ LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);p.addView(v,lp); }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    void updateState() {
        boolean exists=media(this).isFile();
        pick.setEnabled(!busy); apply.setEnabled(!busy);capture.setEnabled(!busy && exists);
        status.setText(busy?"Working...":exists?"Video ready • "+prefs.getString("video_name","Saved video"):"No video selected");
        if (!exists) { selected.setVisibility(View.VISIBLE); preview.stopPlayback(); }
    }
    void updateDisplays(){
        if(displayInfo==null)return;
        DisplayManager dm=(DisplayManager)getSystemService(DISPLAY_SERVICE);
                StringBuilder b=new StringBuilder(); StringBuilder d=new StringBuilder();
        for(Display display:dm.getDisplays()){
            int id=display.getDisplayId();
            b.append("#").append(id).append("  ").append(display.getName()).append("  ").append(display.getState()==Display.STATE_ON?"ON":"OFF").append("\n");
            String engine=prefs.getString("engine_"+id,"No wallpaper engine attached");
            d.append("#").append(id).append(": ").append(engine).append("\n");
        }
        displayInfo.setText(b.toString().trim());
        if(diagnostics!=null)diagnostics.setText(d.toString().trim());
    }
    @Override protected void onResume(){
        super.onResume();
        ((DisplayManager)getSystemService(DISPLAY_SERVICE)).registerDisplayListener(displayListener,null);prefs.registerOnSharedPreferenceChangeListener(listener);
        loadPreview();updateDisplays();if(setup!=null)setup.refresh();
    }
    @Override protected void onPause(){
        ((DisplayManager)getSystemService(DISPLAY_SERVICE)).unregisterDisplayListener(displayListener);prefs.unregisterOnSharedPreferenceChangeListener(listener);
        preview.stopPlayback();
        super.onPause();
    }
    @Override protected void onDestroy(){ worker.shutdown();if(setup!=null)setup.close();super.onDestroy(); }
    private void loadPreview(){
        if(!media(this).isFile())return;
        selected.setVisibility(View.GONE);
        preview.setOnPreparedListener(mp->{mp.setLooping(true);mp.setVolume(0,0);preview.start();});
        preview.setOnErrorListener((mp,a,b)-> {selected.setText("Preview unavailable");selected.setVisibility(View.VISIBLE);return true;});
        preview.setVideoURI(Uri.fromFile(media(this)));
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=PICK || result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();busy=true;updateState();preview.stopPlayback();
        worker.execute(()->{
            String error=null;File scratch=new File(getFilesDir(),"motion.import");
            try {
                String name="Selected video";
                try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}
                try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(scratch)){
                    if(in==null)throw new IOException("Cannot open selected video");
                    byte[] bytes=new byte[65536];int got;while((got=in.read(bytes))!=-1)out.write(bytes,0,got);
                }
                MediaMetadataRetriever r=new MediaMetadataRetriever();
                try {r.setDataSource(scratch.getAbsolutePath());if(!"yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))throw new IOException("Not a supported video");} finally {r.release();}
                // The private video is atomically replaced; wallpaper engines reload after the revision changes.
                android.system.Os.rename(scratch.getAbsolutePath(),media(this).getAbsolutePath());
                prefs.edit().putString("video_name",name).putLong("revision",System.currentTimeMillis()).apply();
            }catch(Exception x){error="Unable to import video. Try a local MP4 (H.264).";scratch.delete();}
            String message=error;
            runOnUiThread(()->{if(isDestroyed())return;busy=false;updateState();loadPreview();if(message!=null)toast(message);});
        });
    }
    private void applyWallpaper(){
        if(!media(this).isFile()){toast("Choose a video first.");return;}
        setup.apply();
    }
    private void saveFrame(){
        if(busy)return;busy=true;updateState();
        worker.execute(()->{
            Uri output=null;String message;
            try {
                Bitmap bitmap;
                MediaMetadataRetriever retriever=new MediaMetadataRetriever();
                try {retriever.setDataSource(media(this).getAbsolutePath());bitmap=retriever.getFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);} finally {retriever.release();}
                if(bitmap==null)throw new IOException();
                ContentValues cv=new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME,"OpenMotion-"+System.currentTimeMillis()+".jpg"); cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/OpenMotion");cv.put(MediaStore.Images.Media.IS_PENDING,1);
                output=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
                if(output==null)throw new IOException();
                try(OutputStream out=getContentResolver().openOutputStream(output)){if(out==null || !bitmap.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException();}finally{bitmap.recycle();}
                ContentValues done=new ContentValues();done.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(output,done,null,null);
                message="Image saved to Gallery / OpenMotion.";
            }catch(Exception e){if(output!=null)getContentResolver().delete(output,null,null);message="Could not export a video frame.";}
            String finalMessage=message;runOnUiThread(()->{if(isDestroyed())return;busy=false;updateState();toast(finalMessage);});
        });
    }
}
