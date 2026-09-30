# SmartPark Frontend

React 19, TypeScript and Vite client for customer, employee and administrator flows.

Configuration is loaded from the repository-root `.env`; `vite.config.ts` sets the root as `envDir`. The supported browser variables are `VITE_API_MODE` and `VITE_API_BASE_URL`. Do not create another frontend environment file.

```bash
npm ci
npm run dev
npm run lint
npm run build
```

Checkout uses `PAYOS` and redirects external payment links with `window.location.assign`. Docker builds this app into an Nginx image and exposes it on port `3000`.
