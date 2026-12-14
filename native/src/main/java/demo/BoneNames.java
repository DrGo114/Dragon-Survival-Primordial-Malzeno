package demo;

import java.util.Set;

/** 第一人称下对骨骼的处理，按物种分开。 */
public final class BoneNames {
    /** 龙形态：照旧藏头颈（否则镜头会被自己脑袋糊住）。 */
    public static final Set<String> HIDE_PRIMORDIAL=Set.of("Neck","neck_01","neck_02","neck_03","head");
    /** 龙娘第一人称的头部骨骼。 */
    public static final Set<String> MAIDEN_HEAD=Set.of("Head","MHead","AllHead");
    private BoneNames(){}
}
