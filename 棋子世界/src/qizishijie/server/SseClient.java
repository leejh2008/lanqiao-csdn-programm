package qizishijie.server;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** 一条 SSE 连接：把待推送的消息放进队列，由 SSE 处理线程写出。 */
public class SseClient {
    public final BlockingQueue<String> queue = new LinkedBlockingQueue<String>();

    public void offer(String message) {
        queue.offer(message);
    }
}
