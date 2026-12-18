package vn.openmotion.wallpaper;

import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.service.wallpaper.WallpaperService;
import android.view.Display;
import android.view.WindowManager;
import android.view.SurfaceHolder;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;

public final class MotionService extends WallpaperService {
    @Override public Engine onCreateEngine() { return new MotionEngine(); }
    private final class MotionEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        private MediaPlayer player;
        private boolean prepared,visible,surfaceReady;
        private SharedPreferences prefs;
        int displayId(){
            try{return ((WindowManager)getDisplayContext().getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getDisplayId();}catch(Exception e){return Display.DEFAULT_DISPLAY;}
        }
        boolean external(){return displayId()!=Display.DEFAULT_DISPLAY;}
        void report(String value){
            int id=displayId();
            Log.i("OpenMotionDex","display="+id+" preview="+isPreview()+" "+value);
            if(prefs!=null && !isPreview())prefs.edit().putString("engine_"+id,value).apply();
        }
        @Override public void onCreate(SurfaceHolder holder){
            super.onCreate(holder);setTouchEventsEnabled(false);
            prefs=MainActivity.settings(MotionService.this);
            prefs.registerOnSharedPreferenceChangeListener(this);
            report("Wallpaper engine created");
        }
        @Override public void onSurfaceCreated(SurfaceHolder holder){super.onSurfaceCreated(holder);surfaceReady=true;reload();}
        @Override public void onSurfaceChanged(SurfaceHolder holder,int format,int width,int height){
            super.onSurfaceChanged(holder,format,width,height);
            if(player==null&&surfaceReady&&MainActivity.media(MotionService.this).isFile())reload();
        }
        @Override public void onVisibilityChanged(boolean shown){
            visible=shown;if(shown&&player==null&&surfaceReady&&MainActivity.media(MotionService.this).isFile())reload();playback();
        }
        @Override public void onSurfaceDestroyed(SurfaceHolder holder){surfaceReady=false;release();report("Wallpaper surface detached");super.onSurfaceDestroyed(holder);}
        @Override public void onDestroy(){
            surfaceReady=false;release();report("Wallpaper engine disconnected");
            if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(this);
            super.onDestroy();
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if("revision".equals(key)&&surfaceReady)reload();}
        private void release(){
            prepared=false;MediaPlayer old=player;player=null;
            if(old!=null){try{old.release();}catch(Exception ignored){}}
        }
        private void reload(){
            release();
            if(!surfaceReady||!getSurfaceHolder().getSurface().isValid())return;
            if(!external()&&!isPreview()){report("Internal display: video disabled");return;}
            File f=MainActivity.media(MotionService.this);
            if(!f.isFile()){report("External surface attached; select a video");return;}
            // Never lockCanvas on the wallpaper surface. A CPU producer would
            // retain its connection and prevent MediaPlayer's native producer.
            String stage="new player";
            try{
                MediaPlayer p=new MediaPlayer();player=p;
                stage="data source";
                try(FileInputStream stream=new FileInputStream(f)){p.setDataSource(stream.getFD());}
                stage="surface";p.setSurface(getSurfaceHolder().getSurface());
                stage="loop";p.setLooping(true);p.setVolume(0,0);
                p.setOnPreparedListener(mp->{if(player!=mp)return;prepared=true;
                    try{mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);}catch(Exception ignored){}
                    report("External video prepared");playback();
                });
                p.setOnInfoListener((mp,what,extra)->{if(what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)report("External video frames rendering");return false;});
                p.setOnErrorListener((mp,a,b)->{if(player==mp){release();report("Video decoder error: "+a+"/"+b);}return true;});
                stage="prepare";p.prepareAsync();
            }catch(Exception e){Log.e("OpenMotionDex","Failed at "+stage,e);release();report("Video failed at "+stage+": "+e.getClass().getSimpleName());}
        }
        private void playback(){
            if(!prepared||player==null)return;
            try{if(visible){player.start();report("External video playing");}else if(player.isPlaying()){player.pause();report("External video paused (desktop hidden)");}}catch(Exception e){Log.e("OpenMotionDex","Playback failed",e);report("Playback failed");}
        }
    }
}
