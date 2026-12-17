package com.campus.lostfound.module.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.Result;
import com.campus.lostfound.config.JwtUtil;
import com.campus.lostfound.module.user.entity.SysUser;
import com.campus.lostfound.module.user.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "认证与用户中心")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Operation(summary = "学号登录")
    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginReq req) {
        SysUser user = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getStudentNo, req.getStudentNo().trim()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BizException(401, "学号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(403, "账号已被封禁，请联系管理员");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getStudentNo(), user.getRole());
        return Result.ok(Map.of("token", token, "user", user));
    }

    @Operation(summary = "学号注册")
    @PostMapping("/auth/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterReq req) {
        String sno = req.getStudentNo().trim();
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getStudentNo, sno));
        if (exists > 0) {
            throw new BizException(409, "该学号已注册，请直接登录");
        }
        SysUser user = new SysUser();
        user.setStudentNo(sno);
        user.setUsername(req.getUsername().trim());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setCollege(req.getCollege() == null || req.getCollege().isBlank() ? "计算机学院" : req.getCollege().trim());
        user.setPhone(req.getPhone());
        user.setWechat(req.getWechat());
        user.setRole("STUDENT");
        user.setCreditScore(100);
        user.setVerified(1);
        user.setStatus(1);
        userMapper.insert(user);
        String token = jwtUtil.generateToken(user.getId(), user.getStudentNo(), user.getRole());
        return Result.ok(Map.of("token", token, "user", user));
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/users/me")
    public Result<SysUser> me(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        return Result.ok(userMapper.selectById(userId));
    }

    @Operation(summary = "更新当前用户个人资料与联系方式")
    @PutMapping("/users/me")
    public Result<SysUser> updateMe(@RequestBody UpdateProfileReq req, Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        SysUser user = userMapper.selectById(userId);
        if (user == null) throw new BizException(404, "用户不存在");
        if (req.getUsername() != null && !req.getUsername().isBlank()) user.setUsername(req.getUsername().trim());
        if (req.getCollege() != null) user.setCollege(req.getCollege().trim());
        if (req.getPhone() != null) user.setPhone(req.getPhone().trim());
        if (req.getWechat() != null) user.setWechat(req.getWechat().trim());
        userMapper.updateById(user);
        return Result.ok(user);
    }

    @Data
    public static class LoginReq {
        @NotBlank(message = "学号不能为空")
        private String studentNo;
        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @Data
    public static class RegisterReq {
        @NotBlank(message = "学号不能为空")
        private String studentNo;
        @NotBlank(message = "姓名不能为空")
        private String username;
        @NotBlank(message = "密码不能为空")
        private String password;
        private String college;
        private String phone;
        private String wechat;
    }

    @Data
    public static class UpdateProfileReq {
        private String username;
        private String college;
        private String phone;
        private String wechat;
    }
}
