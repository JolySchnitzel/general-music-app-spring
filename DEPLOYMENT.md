# Deploying for free (Render + Supabase)

This app is a normal Spring Boot server, so it needs a host that runs a long-lived
JVM container. **Render** has a genuinely free tier that builds the included
`Dockerfile`. **Supabase** provides the free Postgres database.

> Free-tier caveats (both fine for a student/demo project):
> - Render free services **sleep after ~15 min idle**; the next request takes
>   ~30-60s to wake (cold start).
> - Render free has **no persistent disk**, so uploaded playlist covers are lost
>   on restart/redeploy. Everything else lives in Supabase and persists.

---

## 1. Put the project on GitHub

Render deploys from a Git repo.

```bash
cd general-music-app
git init
git add .
git commit -m "Initial commit"
# create an empty repo on github.com first, then:
git remote add origin https://github.com/<you>/general-music-app.git
git branch -M main
git push -u origin main
```

`.gitignore` already excludes `.env`, `target/`, and `uploads/`, so no secrets are pushed.

---

## 2. Create the Supabase database

1. Go to https://supabase.com → **New project**. Choose a region near you and set a
   strong **database password** (save it).
2. Wait for it to finish provisioning.
3. Click **Connect** (top bar) → **Connection string** → **Session pooler** tab.
   You'll see values like:
   - Host: `aws-0-eu-central-1.pooler.supabase.com`
   - Port: `5432`
   - Database: `postgres`
   - User: `postgres.abcdefghijklmnop`  (note the `postgres.<project-ref>` form)
4. Build these three values for later:

   | Variable            | Value                                                                                  |
   |---------------------|----------------------------------------------------------------------------------------|
   | `DATABASE_URL`      | `jdbc:postgresql://<host>:5432/postgres?sslmode=require`                                |
   | `DATABASE_USERNAME` | `postgres.<project-ref>`                                                                |
   | `DATABASE_PASSWORD` | the password you set in step 1                                                          |

   Example `DATABASE_URL`:
   `jdbc:postgresql://aws-0-eu-central-1.pooler.supabase.com:5432/postgres?sslmode=require`

   > Use the **Session pooler** (port 5432), not the Transaction pooler — this app keeps
   > a connection pool open. `sslmode=require` is mandatory for Supabase.

The database tables are created automatically the first time the app starts.

---

## 3. Deploy on Render

1. Go to https://render.com and sign up (free, GitHub login works).
2. **New → Blueprint**, select your GitHub repo. Render reads `render.yaml` and
   creates the web service. (Or **New → Web Service**, pick the repo, choose
   **Docker**, plan **Free** — same result.)
3. Open the service → **Environment** and fill in the values left blank:

   ```
   SPRING_PROFILES_ACTIVE = postgres,prod        (already set by the blueprint)
   APP_DEMO_DATA_ENABLED  = false                (already set)
   JAVA_TOOL_OPTIONS      = -XX:MaxRAMPercentage=75.0   (already set)

   DATABASE_URL           = <from step 2>
   DATABASE_USERNAME      = <from step 2>
   DATABASE_PASSWORD      = <from step 2>

   SPOTIFY_CLIENT_ID      = <your Spotify client id>
   SPOTIFY_CLIENT_SECRET  = <your Spotify client secret>
   GOOGLE_CLIENT_ID       = <your Google client id>
   GOOGLE_CLIENT_SECRET   = <your Google client secret>
   YOUTUBE_REGION_CODE    = LV
   APP_TOKEN_ENCRYPTION_KEY = <optional, see below>
   ```

4. Click **Create / Deploy**. The first build takes a few minutes (Render builds the
   Docker image). When it's live you'll get a URL like
   `https://general-music-app.onrender.com`.

To create the optional token-encryption key (encrypts OAuth tokens stored in the DB):

```bash
openssl rand -base64 32
```

Leave `APP_TOKEN_ENCRYPTION_KEY` unset if you don't want it — the app still works.

---

## 4. Point OAuth redirect URIs at your live URL

Once you know your Render URL, update the redirect URIs **in both places** — the
provider console AND the Render env vars — or linking will fail.

**Spotify** (developer.spotify.com → your app → Settings → Redirect URIs), add:
```
https://<your-app>.onrender.com/accounts/spotify/callback
```
**Google Cloud Console** (APIs & Services → Credentials → your OAuth client →
Authorized redirect URIs), add:
```
https://<your-app>.onrender.com/accounts/google/callback
```

Then set the matching Render env vars and redeploy:
```
SPOTIFY_REDIRECT_URI = https://<your-app>.onrender.com/accounts/spotify/callback
GOOGLE_REDIRECT_URI  = https://<your-app>.onrender.com/accounts/google/callback
```

---

## 5. First login

There is no demo account in production (`APP_DEMO_DATA_ENABLED=false`), so open the
site and **Register** a new account. Make the first account an admin directly in
Supabase if you need admin access:

1. Supabase → **Table editor** → `app_users`, find your user, note it.
2. In `roles`, confirm a `ROLE_ADMIN` row exists (the app creates `ROLE_USER` and
   `ROLE_ADMIN` on startup).
3. Update your user's `role_id` to the `ROLE_ADMIN` id (Table editor → edit row), or
   run in the **SQL editor**:
   ```sql
   update app_users
   set role_id = (select id from roles where name = 'ROLE_ADMIN')
   where username = '<your-username>';
   ```
4. Log out and back in.

---

## Free alternatives to Render

If you prefer another free host, the same Docker image + Supabase env vars work on:
- **Koyeb** (free instance, deploys from GitHub/Dockerfile)
- **Google Cloud Run** (generous free tier, scales to zero; needs a billing account on file)

Avoid Vercel/Netlify — they don't run a persistent JVM server.
