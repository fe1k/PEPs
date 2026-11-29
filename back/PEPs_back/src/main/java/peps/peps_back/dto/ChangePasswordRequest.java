package peps.peps_back.dto;

/**
 * Request payload for resetting or updating a user's password.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class ChangePasswordRequest {

    private String newPassword;

    public ChangePasswordRequest() {
    }

    /**
     * Parameterized constructor for password change requests.
     *
     * @param newPassword new plaintext password to hash and store
     */
    public ChangePasswordRequest(String newPassword) {
        this.newPassword = newPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}