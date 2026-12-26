package demo;

/** Game ticks, measured from the end of the authored animation. */
final class FlowTiming {
    private FlowTiming() {}
    // A charge begun three ticks before recovery covers the entire precision window.
    static final int CHARGE_TICKS=8;
    static boolean charged(long ticks){return ticks>=CHARGE_TICKS;}
    static int percent(long ticks){return (int)Math.clamp(ticks,0,CHARGE_TICKS)*100/CHARGE_TICKS;}
    static final int TOTAL=10, CENTER=7;
    static boolean precise(double age){return age>=CENTER-2 && age<CENTER+2;}
    static float bonus(int rank,long age){
        return rank>0 && precise(age) ? 1f+(5+5*Math.min(rank,6))/100f : 1f;
    }
    static int duration(int ticks,float damage){return damage>1?(ticks*4+4)/5:ticks;}
    static int burstDuration(int ticks,double distance,float damage){
        // Stay below the vanilla 3.9 blocks/tick motion packet clamp even when aiming along one axis.
        int ideal=damage>1 ? Math.round(ticks/1.25f) : ticks;
        return Math.max(ideal,(int)Math.ceil(distance/3.85));
    }
    static int frames(int tick,float damage){return damage>1 && tick%4==3?2:1;}
    static int stacks(boolean learned, String previous, String current, int count){
        if(previous.isEmpty())return learned?1:0;
        return previous.equals(current)?0:Math.clamp(count+1,1,4);
    }
}
