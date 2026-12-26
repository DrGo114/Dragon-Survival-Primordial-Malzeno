package demo;

// javac -d <tmp> src/main/java/demo/FlowTiming.java tools/FlowTimingTest.java
// java -ea -cp <tmp> demo.FlowTimingTest
public class FlowTimingTest {
    public static void main(String[] args){
        if(!FlowTimingTest.class.desiredAssertionStatus())throw new IllegalStateException("Enable -ea");
        for(int tick=-1;tick<=11;tick++){
            for(int rank=0;rank<=6;rank++){
                float expected=(rank==0||tick<5||tick>=9)?1f:1.05f+.05f*rank;
                assert Math.abs(FlowTiming.bonus(rank,tick)-expected)<.00001;
            }
        }
        for(int[] row:new int[][]{{7,20,6},{4,10,3},{5,14,4}}){
            for(float damage:new float[]{1,1.35f}){
                int ticks=FlowTiming.burstDuration(row[0],row[1],damage);
                assert ticks==(damage>1?row[2]:row[0]);
                double speed=(double)row[1]/ticks;
                assert speed<3.9 && Math.abs(speed*ticks-row[1])<.0001;
            }
        }
        assert !FlowTiming.charged(7) && FlowTiming.charged(8);
        assert FlowTiming.percent(7)<100 && FlowTiming.percent(8)==100 && FlowTiming.percent(20)==100;
        for(int t=5;t<=8;t++){
            assert FlowTiming.precise(t) && FlowTiming.charged(t+3);
        }
        for(int length=1;length<100;length++){
            for(float damage:new float[]{1,1.1f,1.35f}){
                int age=0,time=0;
                while(age<length)age+=FlowTiming.frames(time++,damage);
                assert time==FlowTiming.duration(length,damage);
            }
        }
        for(boolean learned:new boolean[]{false,true}){
            int n=0;
            String prev="";
            for(String move:new String[]{"ruin_burst","ripper_lance","heart_stab","hagun_slash"}){
                n=FlowTiming.stacks(learned,prev,move,n);
                prev=move;
            }
            assert n==(learned?4:3);
            assert FlowTiming.stacks(learned,prev,prev,n)==0;
        }
        System.out.println("Timing, ranks, frame cadence and Arcblade assertions passed");
    }
}
