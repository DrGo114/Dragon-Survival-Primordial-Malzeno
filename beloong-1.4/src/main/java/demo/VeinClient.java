package demo;

/** 客户端缓存的 HUD 数据。 */
final class VeinClient {
    static volatile int vein=0;
    static volatile int balance=0;
    static volatile String form="normal";
    static volatile boolean empowered=false;
    /** 龙脉"刚刚充满"的本地时间戳，用于播一次提示音与扫光。 */
    static volatile long fullAt=0;

    static void reset(){
        vein=0;
        balance=0;
        form="normal";
        empowered=false;
        fullAt=0;
    }

    static void accept(VeinSync p){
        boolean was= vein>=6;
        vein=p.vein();balance=p.balance();form=p.form();empowered=p.empowered();
        if(!was && vein>=6) fullAt=System.currentTimeMillis();
    }
}
