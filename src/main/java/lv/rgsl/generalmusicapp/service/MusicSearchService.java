package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.dto.TrackSearchResultDto;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class MusicSearchService {
    private final List<MusicSearchProvider> providers;

    public MusicSearchService(List<MusicSearchProvider> providers) {
        this.providers = providers;
    }

    public List<TrackSearchResultDto> search(String query, SourcePlatform sourceFilter) {
        return providers.stream()
                .filter(provider -> sourceFilter == null || provider.getSourcePlatform() == sourceFilter)
                .flatMap(provider -> provider.search(query).stream())
                .sorted(Comparator.comparing(TrackSearchResultDto::getSourcePlatform).thenComparing(TrackSearchResultDto::getTitle))
                .toList();
    }
}
