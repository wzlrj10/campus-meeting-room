package com.shixun.meetingroom.service;

import com.shixun.meetingroom.dto.LoginRequest;
import com.shixun.meetingroom.dto.RegisterRequest;
import com.shixun.meetingroom.vo.LoginResponse;
import com.shixun.meetingroom.vo.UserProfileVO;

public interface AuthService {

    LoginResponse login(LoginRequest request);

    UserProfileVO register(RegisterRequest request);

    UserProfileVO currentUser();
}
