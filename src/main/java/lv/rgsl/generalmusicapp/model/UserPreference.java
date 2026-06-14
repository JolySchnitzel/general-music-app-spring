package lv.rgsl.generalmusicapp.model;

import jakarta.persistence.*;

@Entity
@Table(name = "user_preferences")
public class UserPreference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    private AppUser user;

    @Column(nullable = false, length = 10)
    private String language = "en";

    @Column(nullable = false, length = 20)
    private String theme = "light";

    // null means "both / all sources".
    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private SourcePlatform defaultSource = SourcePlatform.SPOTIFY;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public AppUser getUser() {
        return user;
    }

    public void setUser(AppUser user) {
        this.user = user;
    }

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
