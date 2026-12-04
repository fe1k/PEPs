package peps.peps_back.dto;

import peps.peps_back.domain.Species;

/**
 * Data Transfer Object representing an animal species supervised within the PEP'S platform.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class SpeciesDTO {

    private Integer speciesId;
    private String name;
    private String description;

    public SpeciesDTO() {
    }

    public SpeciesDTO(Integer speciesId, String name, String description) {
        this.speciesId = speciesId;
        this.name = name;
        this.description = description;
    }

    /**
     * Maps a {@link Species} JPA entity into a {@link SpeciesDTO}.
     *
     * @param species the domain entity to convert
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static SpeciesDTO fromEntity(Species species) {
        if (species == null) {
            return null;
        }
        return new SpeciesDTO(
                species.getSpeciesId(),
                species.getName(),
                species.getDescription()
        );
    }

    public Integer getSpeciesId() {
        return speciesId;
    }

    public void setSpeciesId(Integer speciesId) {
        this.speciesId = speciesId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}