package demo;

public class SuperMotionTest {
    static int input(int interval,int... keys){
        SuperMotion motion=new SuperMotion();
        int tick=100,result=0;
        for(int key:keys)result=motion.press(key,tick+=interval);
        return result;
    }

    public static void main(String[] args){
        if(!SuperMotionTest.class.desiredAssertionStatus())throw new IllegalStateException("Enable -ea");
        for(int side:new int[]{4,6}){
            assert input(2,2,side,2,side,1)==side;
            assert input(2,2,side,2,1,side)==side;
            assert input(1,2,side,2,side)==0;
            assert input(4,2,side,2,side,1)==0;
            assert input(1,2,side,2,10-side,1)==0;
            assert input(1,2,side,2,side,1,1)==0;
        }
        for(int b=-100;b<=100;b++){
            assert SuperMotion.ready(b)==(Math.abs(b)>=45);
            if(SuperMotion.ready(b))assert SuperMotion.spend(b)==Integer.signum(b)*(Math.abs(b)-45);
        }
        for(int sign:new int[]{-1,1}){
            int balance=sign*100;
            for(int expected:new int[]{55,10}){
                assert SuperMotion.ready(balance);
                balance=SuperMotion.spend(balance);
                assert balance==sign*expected;
            }
            assert !SuperMotion.ready(balance);
            assert SuperMotion.ready(sign*45) && SuperMotion.spend(sign*45)==0;
        }
        for(boolean tide:new boolean[]{false,true})for(int charges=0;charges<=6;charges++){
            assert SuperMotion.veins(tide,"normal",charges)==0;
            assert SuperMotion.veins(tide,"blood_erosion",charges)==(tide?charges:0);
            assert SuperMotion.veins(tide,"amala",charges)==(tide?0:charges);
            assert Math.abs(SuperMotion.ratio(charges)-(.5+charges*.1))<1e-6;
        }
        assert SuperMotion.execute(false,false,20,20,21,false,false);
        assert !SuperMotion.execute(false,false,1,21,21,true,true);
        assert !SuperMotion.execute(false,true,1,20,21,true,true);
        assert !SuperMotion.execute(true,false,1,20,21,false,true);
        assert SuperMotion.execute(true,false,3.5f,20,21,true,false);
        assert !SuperMotion.execute(true,false,3.51f,20,21,true,false);
        assert SuperMotion.execute(true,false,5,20,21,true,true);
        assert !SuperMotion.execute(true,false,5.01f,20,21,true,true);
        System.out.println("Super motion, cost, forms and execution thresholds passed");
    }
}
