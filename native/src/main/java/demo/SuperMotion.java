package demo;

/** Physical press edges only. Overlap is fine; held keys do not count twice. */
final class SuperMotion {
    static final int DOWN=2, FORWARD=6, BACK=4, USE=1;
    private int step, side, start, last, useAt=-100;

    void clear(){ step=side=0; useAt=-100; }

    boolean prefix(int now){return step>=3 && now-last<=6 && now-start<=16;}

    int press(int key,int now){
        if(now<last || now-last>6 || now-start>16) clear();
        if(key==USE){
            if(step==4 && now-last<=3) return take();
            if(step==3) useAt=now;
            return 0;
        }
        if(key==DOWN){
            if(step==2) step=3;
            else {clear(); start=now; step=1;}
        } else if(step==1){
            side=key; step=2;
        } else if(step==3 && key==side){
            step=4;
            if(now-useAt<=3) return take();
        } else clear();
        last=now;
        return 0;
    }

    private int take(){int result=side;clear();return result;}

    private static final int COST=45;
    static boolean ready(int balance){return balance>=COST || balance<=-COST;}
    static int spend(int balance){return balance-Integer.signum(balance)*COST;}
    static int veins(boolean tide,String form,int count){
        return (tide?"blood_erosion":"amala").equals(form)?Math.clamp(count,0,6):0;
    }
    static float ratio(int spent){return (5+spent)/10f;}
    static boolean execute(boolean player, boolean boss, float hp,float max,float casterMax,boolean pure,boolean precise){
        if(player)return pure && hp<=max*(precise?.25f:.175f);
        return !boss && max<casterMax;
    }
}
