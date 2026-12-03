package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RegexUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.hmdp.utils.RedisConstants.*;
import static com.hmdp.utils.SystemConstants.USER_NICK_NAME_PREFIX;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Result sendCode(String phone, HttpSession session) {
        // 1. 校验手机号
        // 【修复留痕】RegexUtils.isPhoneInvalid 返回 true 表示格式不合法，原代码误加了 ! 导致合法手机号被拒
        if (RegexUtils.isPhoneInvalid(phone)) {
            return Result.fail("手机号格式错误！");
        }
        // 2. 符合要求，生成 6 位随机验证码
        String code = RandomUtil.randomNumbers(6);
        // 3. 保存验证码到 Redis（有效期 LOGIN_CODE_TTL 分钟）
        stringRedisTemplate.opsForValue().set(LOGIN_CODE_KEY + phone, code, LOGIN_CODE_TTL, TimeUnit.MINUTES);

        // 4. 发送验证码（使用 info 级别日志打印，方便本地联调在控制台直接查看）
        log.info("发送短信验证码成功，手机号：{}，验证码：{}", phone, code);
        return Result.ok();
    }

    @Override
    public Result login(LoginFormDTO loginForm, HttpSession session) {
        // 1. 校验手机号
        // 【修复留痕】去掉原代码中错误的 ! 取反，isPhoneInvalid 为 true 时才拦截
        String phone = loginForm.getPhone();
        if (RegexUtils.isPhoneInvalid(phone)) {
            return Result.fail("手机号格式错误！");
        }
        // 2. 从 Redis 获取验证码并比对
        String cacheCode = stringRedisTemplate.opsForValue().get(LOGIN_CODE_KEY + phone);
        String code = loginForm.getCode();
        if (cacheCode == null || !cacheCode.equals(code)) {
            // 验证码不存在或不一致，返回明确提示
            return Result.fail("验证码错误或已过期！");
        }
        // 3. 根据手机号查询用户 select * from tb_user where phone = ?
        User user = query().eq("phone", phone).one();
        // 4. 判断用户是否存在，不存在则自动注册
        if (user == null) {
            user = createUserWithPhone(phone);
        }

        // 5. 保存用户信息到 Redis 中
        // 5.1 随机生成 token，作为登录令牌
        String token = UUID.randomUUID().toString(true);
        // 5.2 将 UserDTO 转为 Map<String, Object>
        // 【修复留痕】StringRedisTemplate 要求 Hash 的 field 和 value 均为 String；
        // 原代码直接 BeanUtil.beanToMap(userDTO) 会导致 Long 类型的 id 写入时抛 ClassCastException，
        // 且 icon 为 null 时可能触发空指针。此处通过 CopyOptions 将所有非空字段统一转为 String。
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);
        Map<String, Object> userMap = BeanUtil.beanToMap(
                userDTO,
                new HashMap<>(),
                CopyOptions.create()
                        .setIgnoreNullValue(true)
                        .setFieldValueEditor((fieldName, fieldValue) -> fieldValue == null ? "" : fieldValue.toString())
        );
        // 5.3 存储到 Redis
        // 【修复留痕】原代码误写为 LOGIN_USER_KEY + phone，与 RefreshTokenInterceptor 按 token 读取不匹配，导致登录后仍报 401
        String tokenKey = LOGIN_USER_KEY + token;
        stringRedisTemplate.opsForHash().putAll(tokenKey, userMap);
        // 5.4 设置 token 有效期
        stringRedisTemplate.expire(tokenKey, LOGIN_USER_TTL, TimeUnit.MINUTES);
        // 5.5 清理已使用的验证码，避免重复使用
        stringRedisTemplate.delete(LOGIN_CODE_KEY + phone);

        // 6. 返回 token 给前端
        return Result.ok(token);
    }

    private User createUserWithPhone(String phone) {
        // 1. 创建用户
        User user = new User();
        user.setPhone(phone);
        user.setNickName(USER_NICK_NAME_PREFIX + RandomUtil.randomString(10));
        // 2. 保存用户到数据库（MyBatis-Plus 会自动回填主键 id）
        save(user);
        // 【修复留痕】原代码误写为 return null; 会导致新用户首次登录时后续拷贝 UserDTO 报 NullPointerException
        return user;
    }
}
