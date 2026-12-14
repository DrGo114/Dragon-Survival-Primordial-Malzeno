package demo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 客户端模型位置偏移：第一人称 / 背包预览 / 第三人称 分开配置。
 *  配置文件在 config/malzeno-client.json，缺失时用默认值（只有第一人称后移 0.5）。 */
public final class ClientOffsets {
    public static final double[] FIRST_PERSON={0,0,0.6};
    public static final double[] INVENTORY={0,0,0};
    public static final double[] THIRD_PERSON={0,-0.8,0};

    private static double[] fp=FIRST_PERSON,inv=INVENTORY,tp=THIRD_PERSON;
    private static long stamp=-1;

    static void reload(){
        try{
            Path p=FMLPaths.CONFIGDIR.get().resolve("malzeno-client.json");
            if(!Files.exists(p)){writeDefault(p);return;}
            long t=Files.getLastModifiedTime(p).toMillis();
            if(t==stamp)return;
            stamp=t;
            try(Reader r=Files.newBufferedReader(p,StandardCharsets.UTF_8)){
                JsonObject o=JsonParser.parseReader(r).getAsJsonObject();
                fp=read(o,"first_person",FIRST_PERSON);
                inv=read(o,"inventory",INVENTORY);
                tp=read(o,"third_person",THIRD_PERSON);
                zoom=o.has("third_person_distance_scale")?o.get("third_person_distance_scale").getAsDouble():2.0;
                boost=o.has("third_person_growth_boost")?o.get("third_person_growth_boost").getAsDouble():0.8;
                pitch=o.has("third_person_pitch")?o.get("third_person_pitch").getAsDouble():0.0;
                grownThreshold=o.has("third_person_grown_threshold")?o.get("third_person_grown_threshold").getAsDouble():20.0;
                grownZoom=o.has("third_person_grown_zoom")?o.get("third_person_grown_zoom").getAsDouble():1.4;
                grownY=o.has("third_person_grown_y")?o.get("third_person_grown_y").getAsDouble():-1.5;
            }
        }catch(Throwable ignored){}
    }

    private static double[] read(JsonObject o,String k,double[] def){
        if(o==null||!o.has(k))return def;
        var e=o.getAsJsonObject(k);
        return new double[]{e.has("x")?e.get("x").getAsDouble():def[0],
                            e.has("y")?e.get("y").getAsDouble():def[1],
                            e.has("z")?e.get("z").getAsDouble():def[2]};
    }

    private static void writeDefault(Path p){
        try{
            Files.createDirectories(p.getParent());
            Files.writeString(p,"{\"first_person\":{\"x\":0.0,\"y\":0.0,\"z\":0.6},\"inventory\":{\"x\":0.0,\"y\":0.0,\"z\":0.0},\"third_person\":{\"x\":0.0,\"y\":-0.8,\"z\":0.0},\"third_person_distance_scale\":2.0,\"third_person_growth_boost\":0.8,\"third_person_pitch\":0.0,\"third_person_grown_threshold\":20.0,\"third_person_grown_zoom\":1.4,\"third_person_grown_y\":-1.5}");
        }catch(Throwable ignored){}
    }

    /** 第一人称（世界里、看自己）。 */
    public static double[] firstPerson(){reload();return fp;}
    /** 背包等 GUI 预览。 */
    public static double[] inventory(){reload();return inv;}
    /** 第三人称（看自己）。 */
    public static double[] thirdPerson(){reload();return tp;}

    private static double zoom=2.0;
    /** 基础倍率（1.0 = 原版），对幼龙也生效。 */
    public static double zoom(){reload();return zoom;}

    private static double boost=0.8;
    /** 体型每超过 1.0 一点，额外再拉远多少（只影响成年）。 */
    public static double growthBoost(){reload();return boost;}

    private static double pitch=0.0;
    /** 第三人称额外俯角（度），等效于机位抬高。 */
    public static double pitch(){reload();return pitch;}

    private static double grownThreshold=20.0;
    private static double grownZoom=1.4;
    private static double grownY=-1.5;
    /** 成长超过这个值后启用「成体档」相机参数。 */
    public static double grownThreshold(){reload();return grownThreshold;}
    /** 成体档额外的距离倍率（叠在 zoom 之上）。 */
    public static double grownZoom(){reload();return grownZoom;}
    /** 成体档第三人称模型的 Y 偏移（更负 = 画面里更靠下，等效机位更高）。 */
    public static double grownY(){reload();return grownY;}
}
