package com.shixun.meetingroom.service;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.dto.ChangePasswordRequest;
import com.shixun.meetingroom.dto.PasswordUpdateRequest;
import com.shixun.meetingroom.dto.UserQuery;
import com.shixun.meetingroom.vo.UserManageVO;

public interface UserService {

    void changeOwnPassword(ChangePasswordRequest request);

    PageResult<UserManageVO> pageManageableUsers(UserQuery query);

    void updateUserPassword(Long userId, PasswordUpdateRequest request);

    void resetUserPassword(Long userId);
}
