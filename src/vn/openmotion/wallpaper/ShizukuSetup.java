package vn.openmotion.wallpaper;

import android.app.Activity;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.Toast;
import rikka.shizuku.Shizuku;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ShizukuSetup {
    private static final int PERMISSION=417;
    private final Activity activity;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean busy=false, bound=false, closed=false;
    private java.util.function.Consumer<String> status;
    private final Shizuku.UserServiceArgs args=new Shizuku.UserServiceArgs(
        new ComponentName("vn.openmotion.wallpaper", "vn.openmotion.wallpaper.DexSetupUserService"))
        .processNameSuffix("dex_setup").daemon(false).version(1);
    private final Shizuku.OnBinderReceivedListener received=()->main.post(this::refresh);
    private final Shizuku.OnBinderDeadListener dead=()->main.post(()->{busy=false;bound=false;refresh();});
    private final Shizuku.OnRequestPermissionResultListener grant=(code,result)->main.post(()->{
        if(closed||code!=PERMISSION)return;
        if(result==PackageManager.PERMISSION_GRANTED){bindAndApply();}
        else{busy=false;message("Shizuku permission denied. Enable OpenMotion in Shizuku.");}
    });
    private final Runnable timeout=()->{
        if(busy&&!closed){cleanup();busy=false;message("Shizuku did not respond. Check that it is running and retry.");}
    };
    private final ServiceConnection connection=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName name,IBinder service){
            if(closed||!busy)return;
            worker.execute(()->{
                String result;
                Parcel data=Parcel.obtain(),reply=Parcel.obtain();
                try{
                    data.writeInterfaceToken(DexSetupUserService.DESCRIPTOR);
                    boolean handled=service.transact(DexSetupUserService.APPLY,data,reply,0);
                    if(!handled)throw new RemoteException("Setup transaction not supported");
                    reply.readException();result=reply.readString();
                }catch(Exception e){result="Setup failed: "+e.getClass().getSimpleName()+": "+e.getMessage();}
                finally{data.recycle();reply.recycle();}
                String finalResult=result;
                main.post(()->{
                    if(closed)return;
                    main.removeCallbacks(timeout);cleanup();busy=false;message(finalResult);
                    Toast.makeText(activity,finalResult,Toast.LENGTH_LONG).show();
                });
            });
        }
        @Override public void onServiceDisconnected(ComponentName name){
            if(!closed&&busy){busy=false;bound=false;main.removeCallbacks(timeout);message("Shizuku service disconnected. Try again.");}
        }
    };
    ShizukuSetup(Activity activity){
        this.activity=activity;
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addBinderDeadListener(dead);
        Shizuku.addRequestPermissionResultListener(grant);
    }
    void setStatusListener(java.util.function.Consumer<String> c){status=c;refresh();}
    void message(String s){if(status!=null&&!closed)status.accept(s);}
    void refresh(){
        if(closed||busy)return;
        try{
            if(!Shizuku.pingBinder()){message("Shizuku not running. Start it with Wireless Debugging.");return;}
            if(Shizuku.isPreV11()){message("Shizuku version too old.");return;}
            if(Shizuku.getUid()!=2000){message("OpenMotion expects Shizuku started in ADB (non-root) mode.");return;}
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){message("Shizuku ready. Tap Apply to request permission.");return;}
            message("Shizuku connected. Ready to apply DeX wallpaper.");
        }catch(Exception e){message("Shizuku unavailable: "+e.getClass().getSimpleName());}
    }
    void apply(){
        if(closed||busy)return;
        try{
            if(!Shizuku.pingBinder()||Shizuku.isPreV11()){refresh();return;}
            if(Shizuku.getUid()!=2000){refresh();return;}
            busy=true;
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){
                message("Waiting for Shizuku permission...");Shizuku.requestPermission(PERMISSION);return;
            }
            bindAndApply();
        }catch(Exception e){busy=false;message("Shizuku error: "+e.getMessage());}
    }
    private void bindAndApply(){
        if(closed)return;
        busy=true;message("Applying to Samsung DeX HOME only...");
        try{
            bound=true;Shizuku.bindUserService(args,connection);
            main.removeCallbacks(timeout);main.postDelayed(timeout,15000);
        }catch(Exception e){bound=false;busy=false;message("Cannot bind Shizuku user service: "+e.getMessage());}
    }
    private void cleanup(){
        if(!bound)return;bound=false;
        try{Shizuku.unbindUserService(args,connection,true);}catch(Exception ignored){}
    }
    void close(){
        closed=true;main.removeCallbacks(timeout);cleanup();worker.shutdownNow();
        Shizuku.removeBinderReceivedListener(received);Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(grant);
    }
}
