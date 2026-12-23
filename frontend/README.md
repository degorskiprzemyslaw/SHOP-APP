# Frontend

Angular application of the shop. See the [main README](../README.md#frontend) for what it does and how to run
it with the rest of the platform.

```bash
npm ci                   # install the dependencies
npm start                # development server at http://localhost:4200, /api is forwarded to the services
npm test                 # tests (Vitest)
npm run build            # production build in dist/frontend/browser
npm run generate:api     # regenerate src/app/api/ from the OpenAPI descriptions (services must be running)
```
