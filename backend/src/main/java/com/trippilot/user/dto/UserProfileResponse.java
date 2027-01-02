package com.trippilot.user.dto;

public class UserProfileResponse {

	private Long userId;
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
    private String profileImageUrl;
    private String bio;
    private boolean agreedToPolicies;
    private boolean admin;

    public UserProfileResponse() {
    }

    public UserProfileResponse(
            Long userId,
            String email,
            String firstName,
            String lastName,
            String phone,
            String profileImageUrl,
            String bio,
            boolean agreedToPolicies,
            boolean admin) {

        this.userId = userId;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.profileImageUrl = profileImageUrl;
        this.bio = bio;
        this.agreedToPolicies = agreedToPolicies;
        this.admin = admin;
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

    /** Whether this person has agreed to the newest terms and privacy policy. */
    public boolean isAgreedToPolicies() {
        return agreedToPolicies;
    }

    /** Whether the admin area is open for this person. */
    public boolean isAdmin() {
        return admin;
    }
}
