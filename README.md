# Events [![Maintainability](https://api.codeclimate.com/v1/badges/f73308e49963d9782643/maintainability)](https://codeclimate.com/github/WISVCH/events/maintainability) [![Test Coverage](https://api.codeclimate.com/v1/badges/f73308e49963d9782643/test_coverage)](https://codeclimate.com/github/WISVCH/events/test_coverage)

Event registration for W.I.S.V. 'Christiaan Huygens'.

Uses [WISVCH/bootstrap-theme](https://github.com/WISVCH/bootstrap-theme) for styling.

## Documentation

All the documentation is on [https://wisvch.github.io/events/](https://wisvch.github.io/events/).

## Contribution

If you want to contribute, awesome! First, pick an issue and self-assign it. Make your changes in a new branch, with the following naming convention:

Fixing a bug? > "fix_short-description-of-bug"  
Implementing a new feature? > "feature_short-description-of-feature"

Once you're satisfied with your changes, create a pull request and give it the label "ready for inspection". You can assign any of the maintainers 
in specific or wait for someone to pick it up. Make sure to include tests and documentation.

Got stuck with your implementation? Create a pull request with an explanation and give it the label "help wanted".

## Development with the devcontainer

The devcontainer (`.devcontainer/`) starts the app container together with PostgreSQL, Mailcatcher, Adminer and a
mock OIDC login server, so you can log in without access to the real CH login.

1. Open the repository in VS Code and choose **Reopen in Container** (after changing anything in `.devcontainer/`,
   use **Rebuild Container**).
2. In the container, run `./gradlew bootRun`. The `devcontainer` profile (`config/application-devcontainer.yml`) is
   active and seeds development data into an empty database.
3. Open http://localhost:8080/events and log in with one of the mock accounts (the admin panel is at
   http://localhost:8080/events/administrator):

   | Username      | Password | Groups              | Role  |
   |---------------|----------|---------------------|-------|
   | `constantijn` | `pwd`    | `sjaarcie`, `beheer` | admin |
   | `christiaan`  | `pwd`    | `sjaarcie`          | committee member |

Forwarded ports:

| Port | Service |
|------|---------|
| 8080 | Events |
| 3093 | Mock OIDC login server (`xdevsoftware/oidc-server-mock`) |
| 1080 | Mailcatcher (all mail sent by the app ends up here) |
| 8082 | Adminer (server `postgres`, user `postgres`, no password) |
| 5432 | PostgreSQL |

The login only works when ports 8080 and 3093 are forwarded to the same port numbers on your machine, because the
browser is redirected to `http://localhost:3093` and back to `http://localhost:8080`. Stop anything else that uses
those ports on your machine (for example a local `oidc-server-mock` container) before opening the devcontainer.

The database runs PostgreSQL 15 (the version CI uses). If you used an older version of this devcontainer, its
database volume may hold data from a newer PostgreSQL version; remove that volume (named `<project>_postgres-data`,
see `docker volume ls`) so it is recreated and seeded again.
