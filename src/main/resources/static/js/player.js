let spotifyPlayer;
let spotifyDeviceId;
let spotifyReadyPromise;

let youtubePlayer = null;
let youtubeApiReadyPromise = null;
let lastYouTubeVideoId = '';

let appPlayerElements;
let activeProvider = null;
let activePlayButton = null;
let activeStatusElement = null;
let activeDurationMs = 0;
let activePositionMs = 0;
let activeIsPlaying = false;
let progressTimer = null;
let progressDragActive = false;
let lastSpotifyStateReadAt = 0;

function formatTime(ms) {
    if (!Number.isFinite(ms) || ms < 0) {
        ms = 0;
    }
    const totalSeconds = Math.floor(ms / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = String(totalSeconds % 60).padStart(2, '0');
    return `${minutes}:${seconds}`;
}

function getButtonTrackInfo(button) {
    const row = button.closest('[data-track-row]');
    const title = button.dataset.title || row?.querySelector('h3')?.textContent?.trim() || 'Unknown title';
    const artist = button.dataset.artist || row?.querySelector('.small-muted')?.textContent?.trim() || 'Unknown artist';
    const image = button.dataset.image || row?.querySelector('img')?.getAttribute('src') || '/images/album-placeholder.svg';
    const source = button.dataset.source;
    const externalId = button.dataset.externalId;
    return { row, title, artist, image, source, externalId };
}

function getBlockedYouTubeIds() {
    try {
        return new Set(JSON.parse(localStorage.getItem('blockedYouTubeIds') || '[]'));
    } catch (error) {
        console.debug('Could not read blocked YouTube IDs from localStorage:', error);
        return new Set();
    }
}

function cssEscapeValue(value) {
    if (window.CSS && typeof CSS.escape === 'function') {
        return CSS.escape(value);
    }
    return String(value).replace(/"/g, '\\"');
}

function markYouTubeIdUnplayable(videoId) {
    if (!videoId) {
        return;
    }

    const blocked = getBlockedYouTubeIds();
    blocked.add(videoId);
    localStorage.setItem('blockedYouTubeIds', JSON.stringify([...blocked]));

    document.querySelectorAll(`[data-play-in-app][data-source="YOUTUBE"][data-external-id="${cssEscapeValue(videoId)}"]`).forEach(button => {
        const row = button.closest('[data-track-row]');
        button.dataset.unplayable = 'true';
        button.disabled = true;
        button.classList.add('disabled');
        button.textContent = 'Skipped';
        button.title = 'This YouTube video cannot be embedded, so it will be skipped.';

        if (row) {
            row.dataset.unplayable = 'true';
            row.style.opacity = '0.55';
            row.style.filter = 'grayscale(0.35)';

            const status = row.querySelector('[data-player-status]');
            if (status) {
                status.textContent = 'Skipped: this YouTube video cannot be embedded inside the app.';
            }
        }
    });
}

function markKnownBlockedYouTubeResults() {
    const blocked = getBlockedYouTubeIds();

    if (!blocked.size) {
        return;
    }

    document.querySelectorAll('[data-play-in-app][data-source="YOUTUBE"]').forEach(button => {
        if (blocked.has(button.dataset.externalId)) {
            markYouTubeIdUnplayable(button.dataset.externalId);
        }
    });
}

function ensureAppPlayerBar() {
    if (appPlayerElements) {
        return appPlayerElements;
    }

    const bar = document.createElement('section');
    bar.id = 'app-player-bar';
    bar.className = 'app-player-bar d-none';
    bar.setAttribute('aria-label', 'In-app audio player');
    bar.innerHTML = `
        <div class="app-player-inner">
            <div class="app-player-left">
                <div id="youtube-player-shell" class="youtube-player-shell d-none">
                    <div id="youtube-sdk-player"></div>
                </div>
                <img id="app-player-cover" class="app-player-cover" src="/images/album-placeholder.svg" alt="Album cover">
                <div class="app-player-meta">
                    <div id="app-player-title" class="app-player-title">Nothing playing</div>
                    <div id="app-player-artist" class="app-player-artist">Choose a track</div>
                    <span id="app-player-source" class="badge text-bg-dark app-player-source">SOURCE</span>
                </div>
            </div>

            <div class="app-player-center">
                <div class="app-player-buttons">
                    <button id="app-player-previous" class="btn btn-sm btn-outline-light" type="button" title="Previous track">⏮</button>
                    <button id="app-player-playpause" class="btn btn-sm btn-light app-player-main-button" type="button" title="Play or pause">▶</button>
                    <button id="app-player-next" class="btn btn-sm btn-outline-light" type="button" title="Next track">⏭</button>
                    <button id="app-player-stop" class="btn btn-sm btn-outline-light" type="button" title="Stop">■</button>
                </div>
                <div class="app-player-progress-row">
                    <span id="app-player-current" class="app-player-time">0:00</span>
                    <input id="app-player-progress" class="form-range app-player-progress" type="range" min="0" max="1000" value="0" step="1" aria-label="Playback progress">
                    <span id="app-player-duration" class="app-player-time">0:00</span>
                </div>
                <div id="app-player-status" class="app-player-status-text">Ready.</div>
            </div>

            <div class="app-player-right">
                <label class="app-player-volume-label" for="app-player-volume">Vol</label>
                <input id="app-player-volume" class="form-range app-player-volume" type="range" min="0" max="100" value="70" step="1" aria-label="Volume">
                <button id="app-player-close" class="btn btn-sm btn-outline-light" type="button" title="Hide player">×</button>
            </div>
        </div>`;

    document.body.appendChild(bar);
    document.body.classList.add('has-app-player');

    appPlayerElements = {
        bar,
        cover: bar.querySelector('#app-player-cover'),
        title: bar.querySelector('#app-player-title'),
        artist: bar.querySelector('#app-player-artist'),
        source: bar.querySelector('#app-player-source'),
        current: bar.querySelector('#app-player-current'),
        duration: bar.querySelector('#app-player-duration'),
        progress: bar.querySelector('#app-player-progress'),
        status: bar.querySelector('#app-player-status'),
        playPause: bar.querySelector('#app-player-playpause'),
        previous: bar.querySelector('#app-player-previous'),
        next: bar.querySelector('#app-player-next'),
        stop: bar.querySelector('#app-player-stop'),
        volume: bar.querySelector('#app-player-volume'),
        close: bar.querySelector('#app-player-close'),
        youtubeShell: bar.querySelector('#youtube-player-shell')
    };

    appPlayerElements.playPause.addEventListener('click', toggleCurrentPlayback);
    appPlayerElements.stop.addEventListener('click', stopCurrentPlayback);
    appPlayerElements.previous.addEventListener('click', () => playNeighbourTrack(-1));
    appPlayerElements.next.addEventListener('click', () => playNeighbourTrack(1));
    appPlayerElements.close.addEventListener('click', () => appPlayerElements.bar.classList.add('d-none'));

    appPlayerElements.volume.addEventListener('input', async () => {
        const volume = Number(appPlayerElements.volume.value);
        try {
            if (activeProvider === 'SPOTIFY' && spotifyPlayer) {
                await spotifyPlayer.setVolume(volume / 100);
            } else if (activeProvider === 'YOUTUBE' && youtubePlayer?.setVolume) {
                youtubePlayer.setVolume(volume);
            }
        } catch (error) {
            setPlayerStatus(error.message);
        }
    });

    appPlayerElements.progress.addEventListener('input', () => {
        progressDragActive = true;
        const previewMs = progressValueToMs();
        appPlayerElements.current.textContent = formatTime(previewMs);
    });

    appPlayerElements.progress.addEventListener('change', async () => {
        const seekMs = progressValueToMs();
        try {
            if (activeProvider === 'SPOTIFY' && spotifyPlayer) {
                await spotifyPlayer.seek(seekMs);
                activePositionMs = seekMs;
            } else if (activeProvider === 'YOUTUBE' && youtubePlayer?.seekTo) {
                youtubePlayer.seekTo(seekMs / 1000, true);
                activePositionMs = seekMs;
            }
        } catch (error) {
            setPlayerStatus(error.message);
        } finally {
            progressDragActive = false;
        }
    });

    return appPlayerElements;
}

function showAppPlayer(trackInfo) {
    const elements = ensureAppPlayerBar();
    const isYouTube = trackInfo.source === 'YOUTUBE';

    elements.bar.classList.remove('d-none');
    elements.cover.src = trackInfo.image || '/images/album-placeholder.svg';
    elements.title.textContent = trackInfo.title;
    elements.artist.textContent = trackInfo.artist;
    elements.source.textContent = trackInfo.source;
    elements.progress.disabled = false;
    elements.volume.disabled = false;
    elements.progress.value = 0;
    elements.current.textContent = '0:00';
    elements.duration.textContent = '0:00';

    // This restores the old layout: the YouTube iframe appears on the left
    // inside the same bottom player bar, next to the cover/title/source.
    elements.youtubeShell.classList.toggle('d-none', !isYouTube);

    updatePlayPauseButton(false);
    updateNeighbourButtons();
}

function setPlayerStatus(message) {
    ensureAppPlayerBar().status.textContent = message || '';
}

// Updates the per-row "playing" note for the currently active track only.
function setActiveTrackStatus(message) {
    if (activeStatusElement) {
        activeStatusElement.textContent = message || '';
    }
}

function updatePlayPauseButton(isPlaying) {
    activeIsPlaying = isPlaying;
    ensureAppPlayerBar().playPause.textContent = isPlaying ? '❚❚' : '▶';
    ensureAppPlayerBar().playPause.title = isPlaying ? 'Pause' : 'Play';
}

function updateProgressUi(positionMs, durationMs) {
    const elements = ensureAppPlayerBar();
    activePositionMs = Number.isFinite(positionMs) ? Math.max(0, positionMs) : 0;
    activeDurationMs = Number.isFinite(durationMs) ? Math.max(0, durationMs) : 0;

    if (!progressDragActive) {
        elements.current.textContent = formatTime(activePositionMs);
        elements.duration.textContent = formatTime(activeDurationMs);
        elements.progress.value = activeDurationMs > 0
            ? Math.min(1000, Math.max(0, Math.round((activePositionMs / activeDurationMs) * 1000)))
            : 0;
    }
}

function progressValueToMs() {
    const progress = Number(ensureAppPlayerBar().progress.value);
    if (!activeDurationMs) {
        return 0;
    }
    return Math.round((progress / 1000) * activeDurationMs);
}

function startProgressTimer() {
    if (progressTimer) {
        clearInterval(progressTimer);
    }

    let lastTick = Date.now();
    progressTimer = setInterval(async () => {
        if (!activeProvider) {
            return;
        }

        const now = Date.now();
        const elapsed = now - lastTick;
        lastTick = now;

        try {
            if (activeProvider === 'SPOTIFY') {
                if (activeIsPlaying && activeDurationMs > 0) {
                    updateProgressUi(Math.min(activeDurationMs, activePositionMs + elapsed), activeDurationMs);
                }

                if (spotifyPlayer && now - lastSpotifyStateReadAt > 4000) {
                    lastSpotifyStateReadAt = now;
                    const state = await spotifyPlayer.getCurrentState();
                    if (state) {
                        applySpotifyState(state);
                    }
                }
            } else if (activeProvider === 'YOUTUBE' && youtubePlayer?.getCurrentTime && youtubePlayer?.getDuration) {
                const duration = youtubePlayer.getDuration() * 1000;
                const position = youtubePlayer.getCurrentTime() * 1000;
                if (Number.isFinite(duration) && duration > 0) {
                    updateProgressUi(position, duration);
                }
            }
        } catch (error) {
            console.debug(error);
        }
    }, 500);
}

function isPlayableButton(button, excludedYouTubeVideoId = null) {
    if (!button || button.disabled || button.dataset.unplayable === 'true') {
        return false;
    }

    if (excludedYouTubeVideoId
        && button.dataset.source === 'YOUTUBE'
        && button.dataset.externalId === excludedYouTubeVideoId) {
        return false;
    }

    return true;
}

function collectPlayableButtons() {
    return Array.from(document.querySelectorAll('[data-play-in-app]'))
        .filter(button => isPlayableButton(button));
}

function getNeighbourPlayableButton(referenceButton, direction, excludedYouTubeVideoId = null) {
    const allButtons = Array.from(document.querySelectorAll('[data-play-in-app]'));
    if (!allButtons.length) {
        return null;
    }

    const startIndex = allButtons.indexOf(referenceButton);
    if (startIndex === -1) {
        const queue = allButtons.filter(button => isPlayableButton(button, excludedYouTubeVideoId));
        return direction > 0 ? (queue[0] || null) : (queue[queue.length - 1] || null);
    }

    for (let i = startIndex + direction; i >= 0 && i < allButtons.length; i += direction) {
        if (isPlayableButton(allButtons[i], excludedYouTubeVideoId)) {
            return allButtons[i];
        }
    }

    return null;
}

function updateNeighbourButtons() {
    const elements = ensureAppPlayerBar();
    elements.previous.disabled = !getNeighbourPlayableButton(activePlayButton, -1);
    elements.next.disabled = !getNeighbourPlayableButton(activePlayButton, 1);
}

function playNeighbourTrack(direction) {
    const next = getNeighbourPlayableButton(activePlayButton, direction);
    if (next) {
        next.click();
    }
}

async function getSpotifyAccessToken() {
    const response = await fetch('/player/spotify-token');
    const data = await response.json();
    if (!response.ok || !data.accessToken) {
        throw new Error(data.error || 'Spotify token is unavailable. Link Spotify again.');
    }
    return data.accessToken;
}

function loadSpotifySdk() {
    return new Promise((resolve, reject) => {
        if (window.Spotify) {
            resolve();
            return;
        }

        window.onSpotifyWebPlaybackSDKReady = () => resolve();

        const existingScript = document.querySelector('script[src="https://sdk.scdn.co/spotify-player.js"]');
        if (existingScript) {
            existingScript.addEventListener('load', resolve, { once: true });
            existingScript.addEventListener('error', () => reject(new Error('Could not load the Spotify Web Playback SDK.')), { once: true });
            return;
        }

        const script = document.createElement('script');
        script.src = 'https://sdk.scdn.co/spotify-player.js';
        script.async = true;
        script.onerror = () => reject(new Error('Could not load the Spotify Web Playback SDK.'));
        document.body.appendChild(script);
    });
}

async function ensureSpotifyPlayerReady() {
    if (spotifyDeviceId) {
        return spotifyDeviceId;
    }
    if (spotifyReadyPromise) {
        return spotifyReadyPromise;
    }

    spotifyReadyPromise = new Promise(async (resolve, reject) => {
        try {
            await loadSpotifySdk();

            spotifyPlayer = new Spotify.Player({
                name: 'General Music App Web Player',
                getOAuthToken: async callback => {
                    try {
                        callback(await getSpotifyAccessToken());
                    } catch (error) {
                        console.error(error);
                    }
                },
                volume: ensureAppPlayerBar().volume.value / 100
            });

            spotifyPlayer.addListener('ready', ({ device_id }) => {
                spotifyDeviceId = device_id;
                resolve(device_id);
            });

            spotifyPlayer.addListener('not_ready', ({ device_id }) => {
                console.warn('Spotify device went offline:', device_id);
            });

            spotifyPlayer.addListener('player_state_changed', state => {
                if (state) {
                    applySpotifyState(state);
                }
            });

            spotifyPlayer.addListener('initialization_error', ({ message }) => reject(new Error(message)));
            spotifyPlayer.addListener('authentication_error', ({ message }) => reject(new Error(message)));
            spotifyPlayer.addListener('account_error', ({ message }) => reject(new Error(message)));
            spotifyPlayer.addListener('playback_error', ({ message }) => setPlayerStatus(`Spotify playback error: ${message}`));

            const connected = await spotifyPlayer.connect();
            if (!connected) {
                reject(new Error('Spotify player could not connect. Make sure your Spotify account is Premium.'));
            }
        } catch (error) {
            reject(error);
        }
    });

    return spotifyReadyPromise;
}

function applySpotifyState(state) {
    if (!state) {
        return;
    }

    // Ignore stray Spotify state events (e.g. the pause we trigger when
    // starting YouTube) so they don't steal the active track's status.
    if (activeProvider === 'YOUTUBE') {
        return;
    }

    const currentTrack = state.track_window?.current_track;
    if (currentTrack) {
        const elements = ensureAppPlayerBar();
        elements.title.textContent = currentTrack.name || elements.title.textContent;
        elements.artist.textContent = (currentTrack.artists || []).map(artist => artist.name).join(', ') || elements.artist.textContent;
        const imageUrl = currentTrack.album?.images?.[0]?.url;
        if (imageUrl) {
            elements.cover.src = imageUrl;
        }
    }

    activeProvider = 'SPOTIFY';
    updateProgressUi(state.position || 0, state.duration || 0);
    updatePlayPauseButton(!state.paused);
    setActiveTrackStatus(state.paused ? '' : 'Playing in this browser.');
    startProgressTimer();
}

function destroyYouTubePlayer() {
    if (youtubePlayer && typeof youtubePlayer.destroy === 'function') {
        try {
            youtubePlayer.destroy();
        } catch (error) {
            console.debug('Could not destroy YouTube player:', error);
        }
    }
    youtubePlayer = null;

    const elements = ensureAppPlayerBar();
    if (elements.youtubeShell) {
        elements.youtubeShell.innerHTML = '<div id="youtube-sdk-player"></div>';
        elements.youtubeShell.classList.add('d-none');
    }
}

async function playSpotifyTrack(trackUri, trackInfo, statusElement) {
    if (!trackUri) {
        throw new Error('Missing Spotify track URI.');
    }

    activeProvider = 'SPOTIFY';
    destroyYouTubePlayer();
    showAppPlayer(trackInfo);
    setPlayerStatus('Starting Spotify player...');
    if (statusElement) {
        statusElement.textContent = 'Starting Spotify player...';
    }

    const deviceId = await ensureSpotifyPlayerReady();
    const accessToken = await getSpotifyAccessToken();

    const response = await fetch(`https://api.spotify.com/v1/me/player/play?device_id=${encodeURIComponent(deviceId)}`, {
        method: 'PUT',
        headers: {
            'Authorization': `Bearer ${accessToken}`,
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({ uris: [trackUri] })
    });

    if (response.status === 204 || response.status === 202) {
        setPlayerStatus('Playing Spotify in this browser.');
        if (statusElement) {
            statusElement.textContent = 'Playing in this browser.';
        }
        updatePlayPauseButton(true);
        startProgressTimer();
        return;
    }

    const errorText = await response.text();
    throw new Error(errorText || `Spotify playback failed with status ${response.status}.`);
}

function loadYouTubeIframeApi() {
    if (window.YT && window.YT.Player) {
        return Promise.resolve();
    }

    if (youtubeApiReadyPromise) {
        return youtubeApiReadyPromise;
    }

    youtubeApiReadyPromise = new Promise((resolve, reject) => {
        const previousReady = window.onYouTubeIframeAPIReady;

        window.onYouTubeIframeAPIReady = () => {
            if (typeof previousReady === 'function') {
                previousReady();
            }
            resolve();
        };

        const existingScript = document.querySelector('script[src="https://www.youtube.com/iframe_api"]');
        if (existingScript) {
            existingScript.addEventListener('load', () => {
                if (window.YT && window.YT.Player) {
                    resolve();
                }
            }, { once: true });
            existingScript.addEventListener('error', () => reject(new Error('Could not load the YouTube IFrame API.')), { once: true });
            return;
        }

        const script = document.createElement('script');
        script.src = 'https://www.youtube.com/iframe_api';
        script.async = true;
        script.onerror = () => reject(new Error('Could not load the YouTube IFrame API.'));
        document.body.appendChild(script);
    });

    return youtubeApiReadyPromise;
}

function extractYouTubeVideoId(value) {
    if (!value) {
        return '';
    }

    const trimmed = String(value).trim();

    if (!trimmed.includes('youtube.') && !trimmed.includes('youtu.be') && !trimmed.includes('/')) {
        return trimmed;
    }

    try {
        const url = new URL(trimmed);
        if (url.hostname.includes('youtu.be')) {
            return url.pathname.replace('/', '').split(/[?&]/)[0];
        }
        if (url.searchParams.get('v')) {
            return url.searchParams.get('v');
        }
        const embedMatch = url.pathname.match(/\/embed\/([^/?#]+)/);
        if (embedMatch) {
            return embedMatch[1];
        }
        const shortsMatch = url.pathname.match(/\/shorts\/([^/?#]+)/);
        if (shortsMatch) {
            return shortsMatch[1];
        }
    } catch (error) {
        const watchMarker = 'watch?v=';
        if (trimmed.includes(watchMarker)) {
            return trimmed.split(watchMarker)[1].split('&')[0];
        }
    }

    return trimmed;
}

async function playYouTubeTrack(videoId, trackInfo, statusElement) {
    const resolvedVideoId = extractYouTubeVideoId(videoId);

    if (!resolvedVideoId) {
        setPlayerStatus('Could not play YouTube video because the video ID was missing.');
        return;
    }

    lastYouTubeVideoId = resolvedVideoId;
    activeProvider = 'YOUTUBE';
    showAppPlayer(trackInfo);
    setPlayerStatus('Loading YouTube player...');
    if (statusElement) {
        statusElement.textContent = 'Loading YouTube player...';
    }

    try {
        if (spotifyPlayer) {
            await spotifyPlayer.pause();
        }
    } catch (error) {
        console.debug('Spotify was not paused before YouTube playback:', error);
    }

    const elements = ensureAppPlayerBar();
    elements.youtubeShell.classList.remove('d-none');
    elements.youtubeShell.innerHTML = '<div id="youtube-sdk-player"></div>';

    await loadYouTubeIframeApi();

    if (youtubePlayer && typeof youtubePlayer.destroy === 'function') {
        try {
            youtubePlayer.destroy();
        } catch (error) {
            console.debug('Could not destroy previous YouTube player:', error);
        }
    }

    youtubePlayer = new YT.Player('youtube-sdk-player', {
        width: '160',
        height: '90',
        videoId: resolvedVideoId,
        playerVars: {
            autoplay: 1,
            controls: 1,
            playsinline: 1,
            rel: 0,
            modestbranding: 1,
            origin: window.location.origin
        },
        events: {
            onReady: event => {
                try {
                    event.target.setVolume(Number(ensureAppPlayerBar().volume.value));
                    event.target.playVideo();
                } catch (error) {
                    console.debug('YouTube autoplay was blocked; use iframe controls:', error);
                }
                setPlayerStatus('YouTube player loaded. Use the embedded player controls or app buttons.');
                if (statusElement) {
                    statusElement.textContent = 'Playing in embedded YouTube player.';
                }
            },
            onStateChange: event => {
                if (!window.YT || !YT.PlayerState) {
                    return;
                }

                if (event.data === YT.PlayerState.PLAYING) {
                    activeProvider = 'YOUTUBE';
                    updatePlayPauseButton(true);
                    const duration = youtubePlayer?.getDuration ? youtubePlayer.getDuration() * 1000 : 0;
                    updateProgressUi(activePositionMs, duration);
                    setPlayerStatus('Playing YouTube inside the app.');
                    setActiveTrackStatus('Playing in embedded YouTube player.');
                    startProgressTimer();
                } else if (event.data === YT.PlayerState.PAUSED) {
                    updatePlayPauseButton(false);
                    setActiveTrackStatus('');
                } else if (event.data === YT.PlayerState.ENDED) {
                    updatePlayPauseButton(false);
                    setActiveTrackStatus('');
                    playNeighbourTrack(1);
                }
            },
            onError: event => {
                console.warn('YouTube player error:', event.data);
                updatePlayPauseButton(false);

                // Errors 101/150 mean the owner blocked embedding for good - hide
                // those permanently. Other errors (2/5/100/153) can be transient,
                // region, or origin related, so skip this attempt but keep the
                // video retryable later instead of blocklisting it forever.
                const ownerBlockedEmbedding = event.data === 101 || event.data === 150;
                if (ownerBlockedEmbedding) {
                    markYouTubeIdUnplayable(resolvedVideoId);
                }

                const nextButton = getNeighbourPlayableButton(activePlayButton, 1, resolvedVideoId);
                destroyYouTubePlayer();

                const reason = ownerBlockedEmbedding
                    ? 'This YouTube video cannot be embedded'
                    : 'YouTube could not play this video inside the app';
                if (statusElement) {
                    statusElement.textContent = reason + '.';
                }
                if (nextButton) {
                    setPlayerStatus(reason + ', so it was skipped. Playing the next track...');
                    setTimeout(() => nextButton.click(), 250);
                } else {
                    setPlayerStatus(reason + ', and there is no next playable track.');
                }
                updateNeighbourButtons();
            }
        }
    });

    updatePlayPauseButton(false);
    updateProgressUi(0, 0);
}

async function toggleCurrentPlayback() {
    try {
        if (activeProvider === 'SPOTIFY' && spotifyPlayer) {
            await spotifyPlayer.togglePlay();
        } else if (activeProvider === 'YOUTUBE' && youtubePlayer) {
            const state = youtubePlayer.getPlayerState();
            if (window.YT && state === YT.PlayerState.PLAYING) {
                youtubePlayer.pauseVideo();
                updatePlayPauseButton(false);
            } else {
                youtubePlayer.playVideo();
                updatePlayPauseButton(true);
            }
        }
    } catch (error) {
        setPlayerStatus(error.message);
    }
}

async function stopCurrentPlayback() {
    try {
        if (activeProvider === 'SPOTIFY' && spotifyPlayer) {
            await spotifyPlayer.pause();
            await spotifyPlayer.seek(0);
        } else if (activeProvider === 'YOUTUBE' && youtubePlayer) {
            youtubePlayer.pauseVideo();
            youtubePlayer.seekTo(0, true);
        }
        updatePlayPauseButton(false);
        updateProgressUi(0, activeDurationMs);
        setPlayerStatus('Stopped.');
        setActiveTrackStatus('');
    } catch (error) {
        setPlayerStatus(error.message);
    }
}

document.addEventListener('click', async event => {
    const button = event.target.closest('[data-play-in-app]');
    if (!button) {
        return;
    }

    event.preventDefault();

    const trackInfo = getButtonTrackInfo(button);
    const statusElement = trackInfo.row ? trackInfo.row.querySelector('[data-player-status]') : null;

    // Clear the previously playing track's status so only the new one shows it.
    if (activeStatusElement && activeStatusElement !== statusElement) {
        activeStatusElement.textContent = '';
    }
    activeStatusElement = statusElement;
    activePlayButton = button;
    updateNeighbourButtons();

    try {
        if (trackInfo.source === 'SPOTIFY') {
            await playSpotifyTrack(`spotify:track:${trackInfo.externalId}`, trackInfo, statusElement);
        } else if (trackInfo.source === 'YOUTUBE') {
            await playYouTubeTrack(trackInfo.externalId, trackInfo, statusElement);
        } else {
            showAppPlayer(trackInfo);
            setPlayerStatus('In-app playback controls are available for Spotify and YouTube results only.');
            if (statusElement) {
                statusElement.textContent = 'In-app playback is available for Spotify and YouTube results only.';
            }
        }
    } catch (error) {
        console.error(error);
        const message = `${error.message} If you changed Spotify scopes, unlink and link Spotify again.`;
        setPlayerStatus(message);
        if (statusElement) {
            statusElement.textContent = message;
        } else {
            alert(message);
        }
    }
});

document.addEventListener('DOMContentLoaded', () => {
    ensureAppPlayerBar();
    markKnownBlockedYouTubeResults();
});
