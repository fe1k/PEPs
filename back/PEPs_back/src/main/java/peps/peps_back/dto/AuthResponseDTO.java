package peps.peps_back.dto;

import java.util.List;

/**
 * Data Transfer Object response payload returned upon successful login ({@code POST /auth/login})
 * or active session inspection ({@code GET /auth/me}).
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class AuthResponseDTO {

    private boolean authenticated;
    private Integer userId;
    private String login;
    private String role;
    private List<SpeciesDTO> supervisedSpecies;
    private String message;

    public AuthResponseDTO() {
    }

    public AuthResponseDTO(
            boolean authenticated,
            Integer userId,
            String login,
            String role,
            List<SpeciesDTO> supervisedSpecies,
            String message) {
        this.authenticated = authenticated;
        this.userId = userId;
        this.login = login;
        this.role = role;
        this.supervisedSpecies = supervisedSpecies;
        this.message = message;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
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

    public List<SpeciesDTO> getSupervisedSpecies() {
        return supervisedSpecies;
    }

    public void setSupervisedSpecies(List<SpeciesDTO> supervisedSpecies) {
        this.supervisedSpecies = supervisedSpecies;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}