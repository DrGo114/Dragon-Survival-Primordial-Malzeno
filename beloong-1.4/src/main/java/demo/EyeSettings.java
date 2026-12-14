package demo;
import java.nio.file.Files;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

record EyeSettings(boolean enabled,boolean glow,boolean halo,boolean trail,int color,
                   double brightness,double width,double seconds) {
    private static final Properties values=new Properties();
    static {
        for(String name:new String[]{"blood","amala"}) {
            String p=name+".";
            for(String option:new String[]{"enabled","glow","halo","trail"}) values.setProperty(p+option,"true");
            values.setProperty(p+"color",name.equals("blood")?"#FC354B":"#61E4EC");
            values.setProperty(p+"brightness","1.0");
            values.setProperty(p+"width_blocks","0.036");
            values.setProperty(p+"lifetime_seconds","0.24");
        }
        var path=FMLPaths.CONFIGDIR.get().resolve("malzeno-eyes.properties");
        try {
            if(Files.exists(path)) try(var in=Files.newBufferedReader(path)){values.load(in);}
            else try(var out=Files.newBufferedWriter(path)){values.store(out,"Maiden pupil and ribbon. Reload on client restart.");}
        } catch(Exception e){com.mojang.logging.LogUtils.getLogger().warn("Reading maiden eye settings",e);}
    }
    static final EyeSettings BLOOD=read("blood."), AMALA=read("amala.");
    private static double number(String key,double fallback,double max) {
        try {double n=Double.parseDouble(values.getProperty(key)); if(Double.isFinite(n)) return Math.clamp(n,0,max);}
        catch(NumberFormatException ignored){}
        return fallback;
    }
    private static boolean on(String key){return on(key,true);}
    private static boolean on(String key,boolean fallback){
        String v=values.getProperty(key);
        return v==null?fallback:Boolean.parseBoolean(v);
    }
    private static EyeSettings read(String p) {
        int rgb=p.equals("blood.")?0xfc354b:0x61e4ec;
        try{rgb=Integer.decode(values.getProperty(p+"color")) & 0xffffff;}catch(NumberFormatException ignored){}
        return new EyeSettings(on(p+"enabled"),on(p+"glow"),on(p+"halo"),on(p+"trail"),rgb,
            number(p+"brightness",1,2),number(p+"width_blocks",0.036,1),number(p+"lifetime_seconds",0.24,3));
    }
}
