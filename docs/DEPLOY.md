# Deploy (free) on Render

One Render **web service** runs the Spring Boot backend, which also serves the built React app, plus one
free **Render PostgreSQL** database. Everything is described in `render.yaml` (a Render "Blueprint").

## 1. Put the code on a public GitHub repo
```bash
cd ~/Desktop/ai-support-agent
gh auth login                                   # sign in to your GitHub
git add . && git commit -m "ShopEasy AI support agent"
gh repo create ai-support-agent --public --source=. --push
```
Check on GitHub that there is **no `.env` file** in the repo (it is in `.gitignore`).

## 2. Create the Blueprint on Render
1. Sign in at https://dashboard.render.com (Google or GitHub).
2. **New → Blueprint** → connect GitHub (or paste the public repo URL) → pick `ai-support-agent`.
3. Render shows: web service `shopeasy-support-agent` + database `shopeasy-db`.
4. It asks for **GEMINI_API_KEY**: paste your key from https://aistudio.google.com/apikey.
5. Click **Apply**. The first build takes about 5-10 minutes.

## 3. Check
- `https://<your-service>.onrender.com/api/customers` shows 3 customers.
- `https://<your-service>.onrender.com` opens the app. Pick Rahul and click an example.
- MCP endpoint: `https://<your-service>.onrender.com/mcp`.

## Notes
- Free web services **sleep after 15 minutes** without traffic. The first request after that takes about
  1 minute. Open the link once before a demo.
- Free Render PostgreSQL databases **expire after 30 days**. For a longer life, create a free Neon database
  and set `DATABASE_URL` (`jdbc:postgresql://HOST/DB?sslmode=require`), `DATABASE_USERNAME` and
  `DATABASE_PASSWORD` on the web service instead.
