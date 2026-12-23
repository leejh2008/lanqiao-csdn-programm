package qizishijie;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

import qizishijie.server.RoomManager;
import qizishijie.server.Server;

/** 《棋子世界》启动入口：默认 8080，被占用时自动往后试到 8090。 */
public class Main {
    public static void main(String[] args) {
        int startPort = 8080;
        if (args.length > 0) {
            try { startPort = Integer.parseInt(args[0]); } catch (Exception ignore) {}
        }
        RoomManager manager = new RoomManager();
        Server server = null;
        int port = startPort;
        for (; port <= startPort + 10; port++) {
            try {
                server = new Server(port, manager);
                break;
            } catch (Exception e) {
                server = null;
            }
        }
        if (server == null) {
            System.out.println("启动失败：端口 " + startPort + " - " + (startPort + 10) + " 都被占用。");
            return;
        }
        server.start();
        String lan = lanIp();
        System.out.println("==============================================");
        System.out.println("  棋子世界 已启动（Java 服务端）");
        System.out.println("  本机访问：http://localhost:" + port);
        if (lan != null) System.out.println("  局域网访问：http://" + lan + ":" + port);
        System.out.println("  跨外网：保持本窗口不关，双击“开公网隧道.bat”");
        System.out.println("  对局说明：房主先手（五子棋黑 / 象棋红 / 国象白 / 围棋黑 / 跳棋黑）");
        System.out.println("  按 Ctrl+C 停止服务");
        System.out.println("==============================================");
    }

    private static String lanIp() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                if (ni.isLoopback() || !ni.isUp() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignore) {}
        return null;
    }
}
