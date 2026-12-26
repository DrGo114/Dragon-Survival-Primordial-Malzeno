package demo;

/** 服务端同步给客户端的隐藏招式本地状态，避免普通跳跃误触发踩头的快速下落。 */
final class HiddenLocal {
    static boolean stomp,fast;
    static int superUntil;
    private HiddenLocal() {}
}
