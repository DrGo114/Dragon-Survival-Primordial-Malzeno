package demo;

/** Age is the actual Dragon Survival growth coordinate of the dragon form. */
public final class NativeBalance {
    private NativeBalance() {}

    public static float sword(double growth) {
        double g = Math.clamp(growth, 10, 300);
        if (g <= 40) return (float)(6 + (g - 10) / 15);
        if (g <= 60) return (float)(8 + (g - 40) / 40);
        return (float)(8.5 + (g - 60) / 160);
    }

    // The single maiden progress bar represents elapsed growth ticks across all stages.
    record Stage(double min, double max, int ticks) {}
    static final class Curve {
        private final Stage[] stages;
        final int total;
        Curve(Stage... stages) {
            this.stages = stages;
            int sum = 0;
            for (var s : stages) sum = Math.addExact(sum, s.ticks());
            total = sum;
        }

        double toMaiden(double dragon) {
            double ticks = 0;
            for (var s : stages)
                ticks += s.ticks() * Math.clamp((dragon-s.min())/(s.max()-s.min()), 0, 1);
            return 40 + 960 * ticks / total;
        }

        double toDragon(double maiden) {
            double left = total * Math.clamp((maiden-40)/960, 0, 1);
            for (var s : stages) {
                if (left <= s.ticks()) {
                    double value = s.min() + (s.max()-s.min()) * left / s.ticks();
                    // Avoid rounding down an entire level when switching at a boundary.
                    return Math.abs(value - Math.rint(value)) < 1e-9 ? Math.rint(value) : value;
                }
                left -= s.ticks();
            }
            return stages[stages.length-1].max();
        }
    }
}
