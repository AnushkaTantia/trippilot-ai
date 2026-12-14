package com.trippilot.user.dto;

public class UserProfileResponse {

	private Long userId;
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
    private String profileImageUrl;
    private String bio;

    public UserProfileResponse() {
    }

    public UserProfileResponse(
            Long userId,
            String email,
            String firstName,
            String lastName,
            String phone,
            String profileImageUrl,
            String bio) {

        this.userId = userId;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.profileImageUrl = profileImageUrl;
        this.bio = bio;
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }

    public String getBio() {
        return bio;
    }
}
