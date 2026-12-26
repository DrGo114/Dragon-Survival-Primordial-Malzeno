package demo;

/** Path lengths for a locked, downward burst meeting a horizontal floor. */
final class BurstPath {
    private BurstPath() {}

    static double horizontal(double step,double down,double clearance){
        double dive=Math.min(step,Math.max(0,clearance)/down);
        return step-dive*loss(down);
    }

    static double travelled(double forward,double drop,double down){
        return Math.max(0,forward)+Math.max(0,drop)/down*loss(down);
    }

    // Fraction of the dive spent on something other than horizontal displacement.
    private static double loss(double down){
        return 1-Math.sqrt(Math.max(0,1-down*down));
    }
}
