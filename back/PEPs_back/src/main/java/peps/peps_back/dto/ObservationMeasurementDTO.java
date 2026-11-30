package peps.peps_back.dto;

import java.time.LocalDateTime;
import peps.peps_back.domain.IoTModule;
import peps.peps_back.domain.ObservationMeasurement;
import peps.peps_back.domain.Species;
import peps.peps_back.domain.User;

/**
 * Data Transfer Object representing a scientific {@link ObservationMeasurement}
 * with flattened species, module, and user provenance metadata.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class ObservationMeasurementDTO {

    private Integer observationId;
    private LocalDateTime recordedAt;
    private String dataSource;
    private String measurementType;
    private Double numericValue;
    private String textValue;
    private String jsonData;
    private Integer speciesId;
    private String speciesName;
    private Integer moduleId;
    private String moduleName;
    private Integer userId;
    private String userLogin;

    public ObservationMeasurementDTO() {
    }

    /**
     * Full constructor for explicit DTO instantiation.
     *
     * @param observationId   unique observation identifier
     * @param recordedAt      timestamp when the measurement was recorded
     * @param dataSource      origin of the measurement (e.g., {@code IOT_SENSOR}, {@code EXTERNAL_SYSTEM}, {@code MANUAL_ENTRY})
     * @param measurementType scientific metric category
     * @param numericValue    optional quantitative measurement value
     * @param textValue       optional qualitative behavioral note
     * @param jsonData        optional structured JSON payload
     * @param speciesId       identifier of the classified species
     * @param speciesName     name of the classified species
     * @param moduleId        optional transmitting IoT module ID
     * @param moduleName      optional transmitting IoT module name
     * @param userId          optional ID of the user who entered the observation
     * @param userLogin       optional login of the user who entered the observation
     */
    public ObservationMeasurementDTO(
            Integer observationId,
            LocalDateTime recordedAt,
            String dataSource,
            String measurementType,
            Double numericValue,
            String textValue,
            String jsonData,
            Integer speciesId,
            String speciesName,
            Integer moduleId,
            String moduleName,
            Integer userId,
            String userLogin) {
        this.observationId = observationId;
        this.recordedAt = recordedAt;
        this.dataSource = dataSource;
        this.measurementType = measurementType;
        this.numericValue = numericValue;
        this.textValue = textValue;
        this.jsonData = jsonData;
        this.speciesId = speciesId;
        this.speciesName = speciesName;
        this.moduleId = moduleId;
        this.moduleName = moduleName;
        this.userId = userId;
        this.userLogin = userLogin;
    }

    /**
     * Maps an {@link ObservationMeasurement} domain entity into a flat DTO.
     *
     * @param measurement domain entity to project
     * @return mapped DTO, or {@code null} if input is {@code null}
     */
    public static ObservationMeasurementDTO fromEntity(ObservationMeasurement measurement) {
        if (measurement == null) {
            return null;
        }
        Species species = measurement.getSpecies();
        IoTModule module = measurement.getModule();
        User user = measurement.getUser();

        return new ObservationMeasurementDTO(
                measurement.getObservationId(),
                measurement.getRecordedAt(),
                measurement.getDataSource(),
                measurement.getMeasurementType(),
                measurement.getNumericValue(),
                measurement.getTextValue(),
                measurement.getJsonData(),
                species != null ? species.getSpeciesId() : null,
                species != null ? species.getName() : null,
                module != null ? module.getModuleId() : null,
                module != null ? module.getName() : null,
                user != null ? user.getUserId() : null,
                user != null ? user.getLogin() : null
        );
    }

    public Integer getObservationId() {
        return observationId;
    }

    public void setObservationId(Integer observationId) {
        this.observationId = observationId;
    }

    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(LocalDateTime recordedAt) {
        this.recordedAt = recordedAt;
    }

    public String getDataSource() {
        return dataSource;
    }

    public void setDataSource(String dataSource) {
        this.dataSource = dataSource;
    }

    public String getMeasurementType() {
        return measurementType;
    }

    public void setMeasurementType(String measurementType) {
        this.measurementType = measurementType;
    }

    public Double getNumericValue() {
        return numericValue;
    }

    public void setNumericValue(Double numericValue) {
        this.numericValue = numericValue;
    }

    public String getTextValue() {
        return textValue;
    }

    public void setTextValue(String textValue) {
        this.textValue = textValue;
    }

    public String getJsonData() {
        return jsonData;
    }

    public void setJsonData(String jsonData) {
        this.jsonData = jsonData;
    }

    public Integer getSpeciesId() {
        return speciesId;
    }

    public void setSpeciesId(Integer speciesId) {
        this.speciesId = speciesId;
    }

    public String getSpeciesName() {
        return speciesName;
    }

    public void setSpeciesName(String speciesName) {
        this.speciesName = speciesName;
    }

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public String getModuleName() {
        return moduleName;
    }

    public void setModuleName(String moduleName) {
        this.moduleName = moduleName;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUserLogin() {
        return userLogin;
    }

    public void     setUserLogin(String userLogin) {
        this.userLogin = userLogin;
    }
}