package vn.openmotion.wallpaper;

import android.content.ComponentName;
import android.content.Context;
import android.os.*;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.Objects;

/** Only exposes a narrowly-scoped operation: bind this app's wallpaper to DeX HOME. */
public final class DexSetupUserService extends Binder {
    public static final String DESCRIPTOR="vn.openmotion.wallpaper.IDexSetup";
    public static final int APPLY=IBinder.FIRST_CALL_TRANSACTION;
    private static final int DESTROY=16777115;
    private static final ComponentName TARGET=new ComponentName("vn.openmotion.wallpaper","vn.openmotion.wallpaper.MotionService");
    private final int appUid;
    public DexSetupUserService(Context context){
        if(context==null||!"vn.openmotion.wallpaper".equals(context.getPackageName()))throw new IllegalArgumentException("Invalid app context");
        appUid=context.getApplicationInfo().uid;
        attachInterface(null,DESCRIPTOR);
    }
    @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
        if(code==INTERFACE_TRANSACTION){reply.writeString(DESCRIPTOR);return true;}
        if(code==DESTROY){
            int caller=Binder.getCallingUid();
            if(caller!=2000&&caller!=appUid)throw new SecurityException("Unauthorized destroy");
            if(reply!=null)reply.writeNoException();
            new Thread(()->{try{Thread.sleep(100);}catch(Exception ignored){}System.exit(0);}).start();
            return true;
        }
        if(code!=APPLY)return super.onTransact(code,data,reply,flags);
        data.enforceInterface(DESCRIPTOR);
        if(Binder.getCallingUid()!=appUid)throw new SecurityException("Unauthorized caller");
        int user=appUid/100000;
        long identity=Binder.clearCallingIdentity();
        try{
            String result=apply(user);
            reply.writeNoException();reply.writeString(result);
        }catch(Throwable e){
            Log.e("OpenMotionShizuku","DeX apply failed",e);
            reply.writeNoException();reply.writeString("Unsupported firmware or rejected request: "+e.getClass().getSimpleName());
        }finally{Binder.restoreCallingIdentity(identity);}
        return true;
    }
    private String apply(int user)throws Exception{
        if(android.os.Process.myUid()!=2000)throw new SecurityException("Non-root Shizuku shell required");
        Class<?> wm=Class.forName("android.app.WallpaperManager");
        int dex=wm.getField("FLAG_DISPLAY_DEX").getInt(null),system=wm.getField("FLAG_SYSTEM").getInt(null),phone=wm.getField("FLAG_DISPLAY_PHONE").getInt(null);
        if(dex!=8||system!=1||phone!=4)throw new IllegalStateException("Samsung flags unavailable");
        int target=dex|system;
        Class<?> type=Class.forName("android.app.IWallpaperManager");
        IBinder binder=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"wallpaper");
        Object service=Class.forName("android.app.IWallpaperManager$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
        Method get=type.getMethod("semGetWallpaperComponent",int.class,int.class);
        Object phoneBefore=get.invoke(service,phone|system,user);
        Object desktopBefore=get.invoke(service,target,user);
        Class<?> desc=Class.forName("android.app.wallpaper.WallpaperDescription");
        Class<?> builder=Class.forName("android.app.wallpaper.WallpaperDescription$Builder");
        Object b=builder.getConstructor().newInstance();
        builder.getMethod("setComponent",ComponentName.class).invoke(b,TARGET);
        Object value=builder.getMethod("build").invoke(b);
        Method set=type.getMethod("setWallpaperComponentChecked",desc,String.class,int.class,int.class,Bundle.class);
        if(!TARGET.equals(desktopBefore))set.invoke(service,value,"com.android.shell",target,user,new Bundle());
        Object desktopAfter=get.invoke(service,target,user),phoneAfter=get.invoke(service,phone|system,user);
        if(!Objects.equals(phoneBefore,phoneAfter))return "Unexpected phone wallpaper change. Verify settings.";
        if(!TARGET.equals(desktopAfter))return "Samsung did not select OpenMotion for DeX.";
        Log.i("OpenMotionShizuku","DeX HOME verified; phone HOME unchanged. user="+user);
        return "Applied to DeX HOME. Phone wallpaper unchanged.";
    }
}
