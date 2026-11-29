package peps.peps_back.dto;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;

/**
 * Data Transfer Object representing a system user without exposing
 * sensitive credential hashes or lazy JPA proxies.
 *
 * @author Franco Valdebenito
 * @version 2.0
 */
public class UserDTO {

    private Integer userId;
    private String login;
    private String role;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SpeciesDTO> supervisedSpecies;

    public UserDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param userId            unique user identifier
     * @param login             user login handle
     * @param role              RBAC role ({@code ROLE_ADMIN}, {@code ROLE_SOIGNEUR}, {@code ROLE_CHERCHEUR})
     * @param isActive          whether the account is enabled
     * @param createdAt         account creation timestamp
     * @param updatedAt         last modification timestamp
     * @param supervisedSpecies list of species assigned to the user
     */
    public UserDTO(
            Integer userId,
            String login,
            String role,
            Boolean isActive,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<SpeciesDTO> supervisedSpecies) {
        this.userId = userId;
        this.login = login;
        this.role = role;
        this.isActive = isActive;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.supervisedSpecies = supervisedSpecies;
    }

    /**
     * Maps a {@link User} domain entity into a safe {@link UserDTO} projection.
     *
     * @param user domain entity to project
     * @return mapped DTO, or {@code null} if the input entity is {@code null}
     */
    public static UserDTO fromEntity(User user) {
        if (user == null) {
            return null;
        }
        List<SpeciesDTO> speciesList = user.getSupervisedSpecies() == null
                ? Collections.emptyList()
                : user.getSupervisedSpecies().stream()
                .sorted(Comparator.comparing(
                        Species::getSpeciesId,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(s -> new SpeciesDTO(s.getSpeciesId(), s.getName(), s.getDescription()))
                .collect(Collectors.toList());

        return new UserDTO(
                user.getUserId(),
                user.getLogin(),
                user.getRole(),
                user.getIsActive(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                speciesList
        );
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

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<SpeciesDTO> getSupervisedSpecies() {
        return supervisedSpecies;
    }

    public void setSupervisedSpecies(List<SpeciesDTO> supervisedSpecies) {
        this.supervisedSpecies = supervisedSpecies;
    }
}