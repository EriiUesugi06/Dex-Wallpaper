import android.content.ComponentName;
import android.os.IBinder;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import java.lang.reflect.Method;

public final class DexWallpaperSetup {
    private static final ComponentName OPENMOTION=new ComponentName("vn.openmotion.wallpaper","vn.openmotion.wallpaper.MotionService");
    public static void main(String[] args) {
        try{run(args);System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
    public static void run(String[] args)throws Exception{
        if(Process.myUid()!=2000)throw new IllegalStateException("Run from authorized ADB shell.");
        String mode=args.length==0?"status":args[0];
        if(!mode.equals("status")&&!mode.equals("apply"))throw new IllegalArgumentException("status or apply");
        int user=args.length>1?Integer.parseInt(args[1]):0;
        // Do not guess manufacturer flags; resolve and verify them on the local device.
        Class<?> wm=Class.forName("android.app.WallpaperManager");
        int dex=wm.getField("FLAG_DISPLAY_DEX").getInt(null);
        int system=wm.getField("FLAG_SYSTEM").getInt(null);
        int phone=wm.getField("FLAG_DISPLAY_PHONE").getInt(null);
        if(dex!=8||system!=1||phone!=4)throw new IllegalStateException("Unsupported wallpaper flags");
        int which=dex|system;
        Class<?> type=Class.forName("android.app.IWallpaperManager");
        IBinder binder=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"wallpaper");
        Object service=Class.forName("android.app.IWallpaperManager$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
        Method get=type.getMethod("semGetWallpaperComponent",int.class,int.class);
        Object before=get.invoke(service,which,user), phoneBefore=get.invoke(service,phone|system,user);
        System.out.println("DeX HOME before: "+before);System.out.println("Phone HOME before: "+phoneBefore);
        if(mode.equals("status"))return;
        if(OPENMOTION.equals(before)){System.out.println("Already configured.");return;}
        Class<?> description=Class.forName("android.app.wallpaper.WallpaperDescription");
        Class<?> builder=Class.forName("android.app.wallpaper.WallpaperDescription$Builder");
        Object b=builder.getConstructor().newInstance();
        builder.getMethod("setComponent",ComponentName.class).invoke(b,OPENMOTION);
        Object value=builder.getMethod("build").invoke(b);
        Method set=type.getMethod("setWallpaperComponentChecked",description,String.class,int.class,int.class,Bundle.class);
        set.invoke(service,value,"com.android.shell",which,user,new Bundle());
        Object after=get.invoke(service,which,user), phoneAfter=get.invoke(service,phone|system,user);
        System.out.println("DeX HOME after: "+after);System.out.println("Phone HOME after: "+phoneAfter);
        if(!java.util.Objects.equals(phoneBefore,phoneAfter))throw new IllegalStateException("Unexpected phone wallpaper component change");
        if(!OPENMOTION.equals(after))throw new IllegalStateException("System did not select the requested DeX component.");
        System.out.println("OpenMotion selected for DeX HOME; check external engine and visual result.");
    }
}
