package peps.peps_back.dto;

import java.util.List;

/**
 * Request payload for creating a new system user account.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class CreateUserRequest {

    private String login;
    private String password;
    private String role;
    private Boolean isActive;
    private List<Integer> speciesIds;

    public CreateUserRequest() {
    }

    /**
     * Full constructor for user creation requests.
     *
     * @param login      unique login handle
     * @param password   raw password to be hashed with BCrypt
     * @param role       RBAC role ({@code ROLE_ADMIN}, {@code ROLE_SOIGNEUR}, {@code ROLE_CHERCHEUR})
     * @param isActive   optional active flag (defaults to {@code true} if {@code null})
     * @param speciesIds optional list of supervised species IDs
     */
    public CreateUserRequest(
            String login,
            String password,
            String role,
            Boolean isActive,
            List<Integer> speciesIds) {
        this.login = login;
        this.password = password;
        this.role = role;
        this.isActive = isActive;
        this.speciesIds = speciesIds;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public List<Integer> getSpeciesIds() {
        return speciesIds;
    }

    public void setSpeciesIds(List<Integer> speciesIds) {
        this.speciesIds = speciesIds;
    }
}