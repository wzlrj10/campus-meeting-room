package com.shixun.meetingroom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.dto.ChangePasswordRequest;
import com.shixun.meetingroom.dto.PasswordUpdateRequest;
import com.shixun.meetingroom.dto.UserQuery;
import com.shixun.meetingroom.entity.SysRole;
import com.shixun.meetingroom.entity.SysUser;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.SysRoleMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.UserService;
import com.shixun.meetingroom.util.PasswordUtil;
import com.shixun.meetingroom.vo.UserManageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String DEFAULT_PASSWORD = "123456";

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOwnPassword(ChangePasswordRequest request) {
        LoginUser loginUser = requireLoginUser();
        SysUser user = getExistingUser(loginUser.getUserId());
        if (!PasswordUtil.sha256(request.getOldPassword()).equalsIgnoreCase(user.getPasswordHash())) {
            throw new BusinessException("原密码不正确");
        }
        user.setPasswordHash(PasswordUtil.sha256(request.getNewPassword()));
        sysUserMapper.updateById(user);
    }

    @Override
    public PageResult<UserManageVO> pageManageableUsers(UserQuery query) {
        LoginUser loginUser = requireLoginUser();
        List<Long> allowedRoleIds = allowedTargetRoles(loginUser.getRoleCode()).stream().map(SysRole::getId).toList();
        if (allowedRoleIds.isEmpty()) {
            return PageResult.of(List.of(), 0L, query.getCurrent(), query.getSize());
        }

        Long filterRoleId = null;
        if (StringUtils.hasText(query.getRoleCode())) {
            SysRole role = roleByCode(query.getRoleCode());
            if (role == null || !allowedRoleIds.contains(role.getId())) {
                return PageResult.of(List.of(), 0L, query.getCurrent(), query.getSize());
            }
            filterRoleId = role.getId();
        }

        Page<SysUser> page = sysUserMapper.selectPage(new Page<>(query.getCurrent(), query.getSize()),
                new LambdaQueryWrapper<SysUser>()
                        .in(SysUser::getRoleId, allowedRoleIds)
                        .eq(filterRoleId != null, SysUser::getRoleId, filterRoleId)
                        .and(StringUtils.hasText(query.getKeyword()), wrapper -> wrapper
                                .like(SysUser::getRealName, query.getKeyword())
                                .or()
                                .like(SysUser::getUsername, query.getKeyword())
                                .or()
                                .like(SysUser::getDepartment, query.getKeyword()))
                        .eq(SysUser::getDeleted, 0)
                        .orderByAsc(SysUser::getRoleId)
                        .orderByAsc(SysUser::getUsername));
        if (page.getRecords().isEmpty()) {
            return PageResult.of(List.of(), page.getTotal(), page.getCurrent(), page.getSize());
        }
        List<SysRole> roles = sysRoleMapper.selectBatchIds(page.getRecords().stream().map(SysUser::getRoleId).toList());
        Map<Long, SysRole> roleMap = roles.stream().collect(Collectors.toMap(SysRole::getId, role -> role));
        List<UserManageVO> records = page.getRecords().stream().map(user -> toUserManageVO(user, roleMap.get(user.getRoleId()))).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUserPassword(Long userId, PasswordUpdateRequest request) {
        updateManagedPassword(userId, request.getNewPassword());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetUserPassword(Long userId) {
        updateManagedPassword(userId, DEFAULT_PASSWORD);
    }

    private void updateManagedPassword(Long userId, String newPassword) {
        LoginUser loginUser = requireLoginUser();
        SysUser target = getExistingUser(userId);
        SysRole targetRole = sysRoleMapper.selectById(target.getRoleId());
        if (targetRole == null || !canManageRole(loginUser.getRoleCode(), targetRole.getRoleCode())) {
            throw new BusinessException(403, "无权限修改该用户密码");
        }
        if (Objects.equals(loginUser.getUserId(), userId)) {
            throw new BusinessException("请在个人密码中修改自己的密码");
        }
        target.setPasswordHash(PasswordUtil.sha256(newPassword));
        sysUserMapper.updateById(target);
    }

    private List<SysRole> allowedTargetRoles(String managerRoleCode) {
        if (RoleCode.SYS_ADMIN.equals(managerRoleCode)) {
            return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                    .in(SysRole::getRoleCode, RoleCode.STUDENT, RoleCode.TEACHER));
        }
        if (RoleCode.TEACHER.equals(managerRoleCode)) {
            return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, RoleCode.STUDENT));
        }
        return List.of();
    }

    private boolean canManageRole(String managerRoleCode, String targetRoleCode) {
        if (RoleCode.SYS_ADMIN.equals(managerRoleCode)) {
            return RoleCode.STUDENT.equals(targetRoleCode) || RoleCode.TEACHER.equals(targetRoleCode);
        }
        if (RoleCode.TEACHER.equals(managerRoleCode)) {
            return RoleCode.STUDENT.equals(targetRoleCode);
        }
        return false;
    }

    private SysRole roleByCode(String roleCode) {
        return sysRoleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, roleCode));
    }

    private SysUser getExistingUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || Objects.equals(user.getDeleted(), 1)) {
            throw new BusinessException("用户不存在");
        }
        return user;
    }

    private LoginUser requireLoginUser() {
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        return user;
    }

    private UserManageVO toUserManageVO(SysUser user, SysRole role) {
        UserManageVO vo = new UserManageVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRoleCode(role == null ? null : role.getRoleCode());
        vo.setRoleName(role == null ? null : role.getRoleName());
        vo.setDepartment(user.getDepartment());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setStatus(user.getStatus());
        return vo;
    }
}
