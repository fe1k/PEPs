package peps.peps_back.dto;

import java.util.List;

/**
 * Request payload for updating an existing user's profile, role,
 * active status or supervised species assignments.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class UpdateUserRequest {

    private String login;
    private String role;
    private Boolean isActive;
    private List<Integer> speciesIds;


    public UpdateUserRequest() {
    }

    /**
     * Full constructor for user update requests.
     *
     * @param login      updated login handle (optional)
     * @param role       updated RBAC role (optional)
     * @param isActive   updated account active status (optional)
     * @param speciesIds updated list of supervised species IDs (optional)
     */
    public UpdateUserRequest(String login, String role, Boolean isActive, List<Integer> speciesIds) {
        this.login = login;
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