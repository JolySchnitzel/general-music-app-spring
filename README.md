# General Music App

A Spring Boot MVC web app for linking music accounts, searching Spotify and YouTube, and saving results into app-native playlists.

## Features

- Registration and login with Spring Security
- User and administrator roles
- Spotify OAuth linking and real Spotify track search
- Google OAuth linking and real YouTube video search
- App-native playlists with add/remove track actions
- Custom playlist cover image upload, replacement, and removal
- In-app playback bar for Spotify and embeddable YouTube videos
- Automatic skip behavior for YouTube videos that cannot be embedded
- Linked account management
- Audit logs and an admin panel
- Localization resource files

## Run locally

```bash
mvn spring-boot:run
```

Open:

```text
http://127.0.0.1:8080
```

Local demo accounts are created by default:

```text
user / user123
admin / admin123
```

For production, set:

```text
APP_DEMO_DATA_ENABLED=false
```

## Spotify setup

Create a Spotify app and add this redirect URI:

```text
http://127.0.0.1:8080/accounts/spotify/callback
```

Set credentials with environment variables:

```text
SPOTIFY_CLIENT_ID=...
SPOTIFY_CLIENT_SECRET=...
```

Spotify browser playback also requires a Spotify Premium account and these scopes:

```text
user-read-private user-read-email streaming user-read-playback-state user-modify-playback-state
```

If you change Spotify scopes, unlink and link Spotify again.

## Google / YouTube setup

In Google Cloud Console:

1. Enable YouTube Data API v3.
2. Configure the OAuth consent screen.
3. Create OAuth client credentials with application type **Web application**.
4. Add this redirect URI:

```text
http://127.0.0.1:8080/accounts/google/callback
```

Set credentials with environment variables:

```text
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
```

The app requests these Google scopes:

```text
openid email profile https://www.googleapis.com/auth/youtube.readonly
```

## Deployment

**For step-by-step free deployment (Render + Supabase), see [DEPLOYMENT.md](DEPLOYMENT.md).**
The notes below summarise the requirements.

### Where this can run

This is a stateful Spring Boot MVC server (Spring Security uses server-side sessions),
so it needs a long-running JVM host. **Vercel cannot run it** — Vercel only runs
serverless functions / Node/static frontends and has no persistent Java runtime.

Use a JVM-friendly host that can build the included `Dockerfile`:

- **Render**, **Railway**, **Fly.io**, or **Koyeb** all work — point them at this repo /
  Dockerfile and set the environment variables below.

Use **Supabase** (or any managed Postgres) for the database, regardless of which host
runs the app.

### Database: Supabase

1. Create a Supabase project.
2. In **Project Settings → Database → Connection string**, copy the connection
   details (use the **Session pooler**, port `5432`, for a persistent server like this).
3. Set the environment variables:

```text
SPRING_PROFILES_ACTIVE=postgres,prod
DATABASE_URL=jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require
DATABASE_USERNAME=postgres.<project-ref>
DATABASE_PASSWORD=<your-db-password>
```

The schema is created automatically on first start (`HIBERNATE_DDL_AUTO=update`).
`sslmode=require` is mandatory for Supabase.

### Other production variables

```text
SPOTIFY_CLIENT_ID=...
SPOTIFY_CLIENT_SECRET=...
SPOTIFY_REDIRECT_URI=https://your-domain/accounts/spotify/callback
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
GOOGLE_REDIRECT_URI=https://your-domain/accounts/google/callback
YOUTUBE_REGION_CODE=LV
APP_DEMO_DATA_ENABLED=false
APP_UPLOAD_DIR=/persistent/uploads
APP_TOKEN_ENCRYPTION_KEY=<base64-encoded-32-byte-key>
```

Generate the token-encryption key with:

```bash
openssl rand -base64 32
```

Update the Spotify/Google OAuth redirect URIs in their consoles to match your
deployed `https://your-domain/...` callbacks.

Uploaded playlist covers are written to `APP_UPLOAD_DIR`. Serverless/ephemeral
filesystems lose them on restart — mount persistent storage, or treat covers as
optional.

## Build and run a release

```bash
mvn clean package
java -jar target/general-music-app-0.0.1-SNAPSHOT.jar
```

Or with Docker:

```bash
docker build -t general-music-app .
docker run -p 8080:8080 --env-file .env general-music-app
```
