package com.hmdp;

import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.service.IVoucherOrderService;
import com.hmdp.service.IVoucherService;
import com.hmdp.utils.UserHolder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

// 告诉 JUnit：运行这个类之前，先启动整个 Spring Boot 应用（把 Redis、MySQL、Kafka、Service 全加载好）
@SpringBootTest
class ConcurrencyLockTest {

    // 从 Spring 容器中自动注入秒杀订单业务对象（注入的其实是 Spring 动态代理对象）
    @Resource
    private IVoucherOrderService voucherOrderService;

    // 从 Spring 容器中自动注入 Redis 客户端，用于在测试前手动准备/清理 Redis 数据
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 测试 1：同一用户 50 线程同一毫秒抢购（验证 Lua 一人一单 + Redisson 锁）
     */
    // 标记这是一个 JUnit 测试方法；throws InterruptedException 是因为后面的 await() 和 sleep() 可能被中断
    @Test
    void testSameUserConcurrentSeckill() throws InterruptedException {
        // 设定要抢购的优惠券 ID（需确保数据库 tb_seckill_voucher 表里存在该 ID）
        Long voucherId = 10L;
        // 设定模拟抢购的用户 ID
        Long testUserId = 1001L;
        // 设定并发线程数：模拟 50 个并发请求同时打过来
        int threadCount = 50;

        // 往 Redis 写入秒杀券库存为 "100"（对应命令：SET seckill:stock:10 100），确保测试前库存充足
        stringRedisTemplate.opsForValue().set("seckill:stock:" + voucherId, "100");
        // 从 Redis 的“已购买用户集合”中删掉 1001（对应命令：SREM seckill:order:10 1001），确保该用户本次能重新抢
        stringRedisTemplate.opsForSet().remove("seckill:order:" + voucherId, testUserId.toString());

        // 创建一个固定大小为 50 的线程池，最多同时运行 50 个子线程
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        // 创建“发令枪”门闩，初始计数为 1：计数归 0 前，所有调用 startLatch.await() 的线程都会原地等待
        CountDownLatch startLatch = new CountDownLatch(1);
        // 创建“终点线”门闩，初始计数为 50：每跑完 1 个线程减 1，减到 0 时主线程才知道 50 个任务全结束了
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        // 创建线程安全的计数器，初始值为 0，专门记录 50 个线程里有几个抢购成功
        AtomicInteger successCount = new AtomicInteger(0);
        // 创建线程安全的 Map：Key 是失败提示文案（如“不能重复下单”），Value 是该原因出现的次数
        ConcurrentHashMap<String, AtomicInteger> failReasons = new ConcurrentHashMap<>();

        // 循环 50 次，往线程池里提交 50 个并发抢购任务
        for (int i = 0; i < threadCount; i++) {
            // pool.submit(() -> { ... }) 表示把 Lambda 表达式里的代码交给线程池里的某个子线程去异步执行
            pool.submit(() -> {
                // try 块包裹核心测试逻辑，确保就算出异常也能在 finally 里收尾
                try {
                    // 创建一个用户对象，用来伪造“已登录状态”
                    UserDTO user = new UserDTO();
                    // 设置当前线程的用户 ID 为 1001（建议直接写成 testUserId，和上面保持一致）
                    user.setId(1001L);
                    // 把用户放进当前子线程的 ThreadLocal 里；因为没走 HTTP 拦截器，不塞的话业务代码里 UserHolder.getUser() 会报空指针
                    UserHolder.saveUser(user);

                    // 关键代码：子线程运行到这里会立刻暂停（阻塞），等主线程把 startLatch 减到 0 后，50 个线程同一瞬间同时往下冲
                    startLatch.await();

                    // 真正调用你的秒杀接口，拿到返回结果 Result
                    Result result = voucherOrderService.seckillVoucher(voucherId);
                    // 安全判断 result.getSuccess() 是否为 true（用 Boolean.TRUE.equals 可以防止 getSuccess() 为 null 时报空指针）
                    if (Boolean.TRUE.equals(result.getSuccess())) {
                        // 如果抢购成功，把成功计数器原子性 +1
                        successCount.incrementAndGet();
                    } else {
                        // 如果抢购失败，取出后端返回的失败提示语（注意：如果 msg 为 null，下一行会抛空指针）
                        String msg = result.getErrorMsg();
                        // 在 Map 里找这个失败原因：如果还没记录过，就先放入一个初始值为 0 的 AtomicInteger；然后对它的计数 +1
                        failReasons.computeIfAbsent(msg, k -> new AtomicInteger(0)).incrementAndGet();
                    }
                    // 捕获执行过程中可能出现的任何异常（如 Redis 连接超时、空指针等）
                } catch (Exception e) {
                    // 把异常堆栈打印到控制台，方便排查错误
                    e.printStackTrace();
                    // finally 块无论成功还是报错都一定会执行
                } finally {
                    // 清理当前子线程的 ThreadLocal，防止线程池复用线程时把旧用户信息带到别的任务里造成内存泄漏/串号
                    UserHolder.removeUser();
                    // 告诉“终点线”门闩：我这个线程跑完了，计数减 1
                    endLatch.countDown();
                }
            }); // 提交单个任务结束
        } // for 循环结束，此时 50 个任务都已交给线程池

        // 主线程休眠 200 毫秒，留一点时间让 50 个子线程全部启动并停在 startLatch.await() 起跑线上
        Thread.sleep(200);
        // 主线程拉响“发令枪”：把 startLatch 从 1 减为 0，所有 50 个子线程同一微秒被唤醒并同时抢购
        startLatch.countDown();
        // 主线程在“终点线”等待：阻塞直到 50 个子线程全部执行完 endLatch.countDown()、计数归 0 才继续往下走
        endLatch.await();
        // 关闭线程池，不再接收新任务并释放线程资源
        pool.shutdown();

        // 在控制台打印最终统计出的抢购成功次数
        System.out.println("50 并发抢购成功次数: " + successCount.get());
        // 在控制台打印所有失败原因及各自出现的次数，例如 {不能重复下单=49}
        System.out.println("失败原因统计: " + failReasons);

        // JUnit 断言检查：期望成功次数严格等于 1，如果不等于 1 测试就判失败（标红），并打印后面的提示信息
        Assertions.assertEquals(1, successCount.get(), "同一用户只能抢购成功 1 次！");
    }

    /**
     * 测试 2：支付 vs 并发重复支付 / 关单竞争（验证 status = 1 乐观锁）
     */
    // 标记第二个 JUnit 测试方法
    @Test
    void testPayOrderOptimisticLock() throws InterruptedException {
        // 设定要支付的订单 ID（运行前必须替换为你 MySQL tb_voucher_order 表里真实存在且 status=1 的订单号）
        Long orderId = 123456789L;
        // 设定并发线程数：模拟 20 个并发支付请求同时打到同一笔订单上
        int threadCount = 20;

        // 创建固定 20 个线程的线程池
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        // 创建“发令枪”门闩，保证 20 个支付线程同时起跑
        CountDownLatch startLatch = new CountDownLatch(1);
        // 创建“终点线”门闩，等待 20 个支付线程全部跑完
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        // 创建线程安全计数器，统计 20 个请求里有几次支付成功
        AtomicInteger paySuccess = new AtomicInteger(0);

        // 循环 20 次提交并发支付任务
        for (int i = 0; i < threadCount; i++) {
            // 提交单个支付任务给线程池
            pool.submit(() -> {
                try {
                    // 构造当前登录用户对象
                    UserDTO user = new UserDTO();
                    // 设置用户 ID（必须与数据库里这笔订单的 user_id 字段一致，否则 payOrder 会拦住报“订单不存在”）
                    user.setId(1001L);
                    // 将用户信息存入当前子线程的 ThreadLocal
                    UserHolder.saveUser(user);

                    // 原地等待发令枪响
                    startLatch.await();
                    // 并发调用你的订单支付方法（里面靠 WHERE id=? AND status=1 乐观锁防止重复支付）
                    Result res = voucherOrderService.payOrder(orderId);
                    // 如果本次调用返回支付成功
                    if (Boolean.TRUE.equals(res.getSuccess())) {
                        // 支付成功计数原子性 +1
                        paySuccess.incrementAndGet();
                    }
                    // 捕获并忽略异常（注：实际调试建议加上 e.printStackTrace()，避免有报错时被静默吞掉看不见）
                } catch (Exception ignored) {
                } finally {
                    // 清除当前子线程的 ThreadLocal
                    UserHolder.removeUser();
                    // 通知终点线：当前线程执行完毕，计数减 1
                    endLatch.countDown();
                }
            });
        }

        // 主线程等 200ms，确保 20 个支付线程都站到起跑线上
        Thread.sleep(200);
        // 拉响发令枪，20 个支付请求同时发起数据库 UPDATE 竞争
        startLatch.countDown();
        // 等待 20 个线程全部执行结束
        endLatch.await();
        // 关闭线程池
        pool.shutdown();

        // 断言验证：20 个并发支付请求里，最终只能有且仅有 1 次成功，否则测试不通过
        Assertions.assertEquals(1, paySuccess.get(), "同一笔订单只能支付成功 1 次！");
    }
}
