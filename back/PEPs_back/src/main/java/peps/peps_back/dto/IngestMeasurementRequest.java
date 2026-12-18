package peps.peps_back.dto;

import java.time.LocalDateTime;

/**
 * Request payload for ingesting a scientific observation or external/IoT
 * telemetry measurement into the system.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class IngestMeasurementRequest {

    private Integer speciesId;
    private Integer moduleId;
    private String dataSource;
    private String measurementType;
    private Double numericValue;
    private String textValue;
    private String jsonData;
    private LocalDateTime recordedAt;

    /**
     * Default constructor for Jackson deserialization.
     */
    public IngestMeasurementRequest() {
    }

    /**
     * Parameterized constructor for scientific measurement ingestion.
     *
     * @param speciesId       identifier of the observed species (optional if {@code moduleId} is supplied)
     * @param moduleId        optional identifier of the transmitting IoT module
     * @param dataSource      origin of the measurement ({@code MANUAL}, {@code EXTERNAL_API}, or {@code IOT_MODULE}; defaults based on caller if omitted)
     * @param measurementType metric category (e.g., {@code WATER_TEMP}, {@code VOCALIZATION_DURATION})
     * @param numericValue    optional quantitative value
     * @param textValue       optional qualitative behavioral note
     * @param jsonData        optional structured JSON payload
     * @param recordedAt      optional timestamp (defaults to current time if omitted)
     */
    public IngestMeasurementRequest(
            Integer speciesId,
            Integer moduleId,
            String dataSource,
            String measurementType,
            Double numericValue,
            String textValue,
            String jsonData,
            LocalDateTime recordedAt) {
        this.speciesId = speciesId;
        this.moduleId = moduleId;
        this.dataSource = dataSource;
        this.measurementType = measurementType;
        this.numericValue = numericValue;
        this.textValue = textValue;
        this.jsonData = jsonData;
        this.recordedAt = recordedAt;
    }

    public Integer getSpeciesId() {
        return speciesId;
    }

    public void setSpeciesId(Integer speciesId) {
        this.speciesId = speciesId;
    }

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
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

    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(LocalDateTime recordedAt) {
        this.recordedAt = recordedAt;
    }
}