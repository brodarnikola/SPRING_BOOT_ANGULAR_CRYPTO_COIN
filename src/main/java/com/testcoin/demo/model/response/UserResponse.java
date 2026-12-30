package com.testcoin.demo.model.response;

import com.testcoin.demo.model.TUser;

public record UserResponse(int id, String fullName, String address, String postal, String city, float coinValue) {

    public static UserResponse from(TUser user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getAddress(),
                user.getPostal(), user.getCity(), user.getCoinValue());
    }
}
