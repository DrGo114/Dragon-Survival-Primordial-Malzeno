package demo;

// Run with assertions enabled. Includes the shortened Zanshin versions of all three dashes.
public class BurstPathTest {
    public static void main(String[] args){
        if(!BurstPathTest.class.desiredAssertionStatus()) throw new IllegalStateException("Enable -ea");
        int cases=0;
        for(int[] row:new int[][]{{20,7},{20,6},{10,4},{10,3},{14,5},{14,4}}){
            double step=(double)row[0]/row[1];
            for(int pitch=1;pitch<=90;pitch++){
                double down=Math.sin(Math.toRadians(pitch));
                double flat=Math.cos(Math.toRadians(pitch));
                for(double height:new double[]{0,.03,.5,1,2.75,5,9,18,30}){
                    double y=height,x=0,remaining=row[0];
                    for(int i=0;i<row[1];i++){
                        double drop=Math.min(y,down*step);
                        double dx=BurstPath.horizontal(step,down,y);
                        assert Math.hypot(dx,drop)<=step+1e-8;
                        x+=dx;
                        remaining-=BurstPath.travelled(dx,drop,down);
                        y-=drop;
                    }
                    double dive=Math.min(row[0],height/down);
                    assert Math.abs(x-(dive*flat+row[0]-dive))<1e-8;
                    assert Math.abs(remaining)<1e-8;
                    cases++;
                }
            }
        }
        assert BurstPath.travelled(0,0,.8)==0;
        System.out.println(cases+" burst path cases passed");
    }
}
