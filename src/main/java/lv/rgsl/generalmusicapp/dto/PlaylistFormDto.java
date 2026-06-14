package lv.rgsl.generalmusicapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PlaylistFormDto {
    @NotBlank(message = "{validation.playlist.name.required}")
    @Size(max = 120, message = "{validation.playlist.name.size}")
    private String name;

    @Size(max = 1000, message = "{validation.playlist.description.size}")
    private String description;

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
