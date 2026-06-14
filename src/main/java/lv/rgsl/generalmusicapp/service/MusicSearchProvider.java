package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.dto.TrackSearchResultDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import java.util.List;

public interface MusicSearchProvider {
    SourcePlatform getSourcePlatform();
    List<TrackSearchResultDto> search(String query);
}
