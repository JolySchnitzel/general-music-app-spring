package lv.rgsl.generalmusicapp.dto;

import jakarta.validation.constraints.NotBlank;
import lv.rgsl.generalmusicapp.model.SourcePlatform;

public class PreferenceFormDto {
    @NotBlank
    private String language;

    @NotBlank
    private String theme;

    // null means "both / all sources".
    private SourcePlatform defaultSource;

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public SourcePlatform getDefaultSource() {
        return defaultSource;
    }

    public void setDefaultSource(SourcePlatform defaultSource) {
        this.defaultSource = defaultSource;
    }
}
