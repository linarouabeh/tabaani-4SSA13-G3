# TabaaniFront

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.3.0.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

## Réclamations

Open `http://localhost:4200/reclamations` to create, list, update, and delete reclamations. The development proxy forwards `/reclamations/api/reclamations` through the local Gateway at `http://localhost:8988`; the Gateway removes the `/reclamations` route prefix before forwarding requests. Start the team Docker stack, including Gateway and Keycloak, and Reclamation service before using the page.

The frontend uses the Keycloak realm `tabaani` and public client `tabaani-frontend` at `http://localhost:8099`. Sign in through the navigation bar. The HTTP interceptor refreshes the access token and attaches it to API calls, including `/reclamations/api/**`. Keycloak must allow the frontend origin `http://localhost:4200` as a redirect URI/web origin. Other API proxy routes remain configured for the existing Voyages and Covoiturage services.

The Reclamations form still uses sample profiles. Do not treat these as Keycloak accounts or real user IDs: integration with the Users service must provide a stable mapping from the authenticated Keycloak subject to its database user ID before user-specific reclamations are demonstrated.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
