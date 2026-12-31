package com.acme.workreport.service;

import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.dto.ChangePasswordRequest;
import com.acme.workreport.dto.LoginRequest;
import com.acme.workreport.dto.LoginResponse;
import com.acme.workreport.dto.MeResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    MeResponse me(UserAccount account);

    void changePassword(UserAccount account, ChangePasswordRequest request);
}
