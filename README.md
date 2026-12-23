# Peer Tutoring Exchange

Spring Boot Lab 02. A REST API with a directory of tutors and the tutoring offers they list.
Each offer belongs to one tutor, and a tutor can own many offers.

## Setup

You need JDK 17 or newer and Maven 3.9 or newer.

```bash
mvn spring-boot:run     # starts on http://localhost:8080
mvn verify              # runs the tests
```

### Configuration

Settings come from environment variables, with defaults that work out of the box. See `.env.example`:

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8080` |
| `DB_URL` | `jdbc:h2:file:./data/peertutoring` |
| `DB_USERNAME` | `sa` |
| `DB_PASSWORD` | empty |
| `H2_CONSOLE_ENABLED` | `true` |

```bash
cp .env.example .env
set -a; source .env; set +a
mvn spring-boot:run
```

## Database

The app uses H2, a relational database, in file mode. There is nothing to install. Hibernate creates the
tables on first start, and the data is kept in `./data/`, so it survives a restart. Delete that folder to start again.

To look at the tables, open http://localhost:8080/h2-console while the app runs, with:

- JDBC URL: `jdbc:h2:file:./data/peertutoring`
- User: `sa`, with an empty password

| Table | Holds |
|---|---|
| `tutor_profiles` | Tutors, with a unique `email` |
| `tutor_profile_tags` | Subject tags for each tutor |
| `tutoring_offers` | Offers, with foreign key `owner_id` to `tutor_profiles` |
| `tutoring_offer_tags` | Topic tags for each offer |

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/profiles` | Create a tutor |
| GET | `/api/profiles` | List tutors |
| GET | `/api/profiles/{id}` | Get one tutor |
| PUT | `/api/profiles/{id}` | Replace a tutor |
| PATCH | `/api/profiles/{id}` | Change some fields |
| GET | `/api/profiles/search?tag=java` | Find tutors by tag |
| POST | `/api/listings` | Create an offer |
| GET | `/api/listings` | List offers |
| GET | `/api/listings/{id}` | Get one offer |
| PUT | `/api/listings/{id}` | Replace an offer |
| PATCH | `/api/listings/{id}` | Change some fields |
| GET | `/api/listings/search?tag=collections` | Find offers by tag |
| GET | `/api/listings/by-owner/{ownerId}` | List a tutor's offers |

Status codes: 201 for create, 200 for reads and updates, 400 for invalid input, 404 for a missing record or
owner, and 409 for an email that is already in use. No matches gives `[]`.

### Example

```bash
curl -X POST http://localhost:8080/api/profiles -H "Content-Type: application/json" \
  -d '{"name":"Asha Rao","email":"asha@example.test","bio":"Teaches Java to beginners","tags":["java"]}'
```

```json
{"id":1,"name":"Asha Rao","email":"asha@example.test","bio":"Teaches Java to beginners","tags":["java"]}
```

```bash
curl -X POST http://localhost:8080/api/listings -H "Content-Type: application/json" \
  -d '{"title":"Java collections practice","description":"Beginner exercises on lists and maps","tags":["collections"],"ownerId":1}'

curl "http://localhost:8080/api/profiles/search?tag=JAVA"
curl "http://localhost:8080/api/listings/search?tag=collections"
curl http://localhost:8080/api/listings/by-owner/1

curl -X PATCH http://localhost:8080/api/listings/1 -H "Content-Type: application/json" \
  -d '{"title":"Collections practice"}'
```

## DTO decisions

- Each resource has its own create, replace, patch and response record. Controllers never return entities.
- **IDs** are generated and appear only in responses. An `id` sent in a request body is ignored.
- **PUT** needs every editable field. A missing field gives 400.
- **PATCH** changes only the fields supplied. An explicit `null` is treated like a missing field and leaves the
  value unchanged, because every field is required and so cannot be cleared. A blank string or empty tag list gives 400.
- **`ownerId`** is a plain ID in offer requests and responses, not a nested tutor. It can be changed by PUT or PATCH,
  and the new owner must exist.
- **Emails** are stored in lower case, so `ASHA@example.test` conflicts with `asha@example.test`. A unique constraint
  in the database backs up the service check.
- **Tags** are trimmed, stored in lower case and de-duplicated. Search matches the whole tag in any case, so `java`
  does not find `javascript`.

## Verification

`mvn verify` runs these checks, and GitHub Actions runs the same command on every push (see the Actions tab).

| Check | Test |
|---|---|
| Lab sample: create, mixed-case tag search, find by owner | `sampleWalkthrough` |
| Empty lists and searches return `[]` | `emptyListsAndSearchesReturnEmptyArrays` |
| Whole-tag match, each record once | `searchMatchesOnlyTheCompleteTagAndReturnsEachRecordOnce` |
| PUT replaces all fields and keeps the ID | `replaceChangesEveryFieldAndKeepsTheId` |
| PATCH preserves other fields and ignores null | `patchChangesOnlySuppliedFieldsAndIgnoresNull` |
| Duplicate email gives 409 | `duplicateEmailIsAConflict` |
| Invalid input gives 400 | `invalidInputIsABadRequest` |
| Missing record or owner gives 404 | `missingRecordsAndOwnersAreNotFound` |
| Records survive a restart | `RestartPersistenceTest` |

For a manual check, import `postman/peer-tutoring-exchange.postman_collection.json` into Postman and run it from top
to bottom on an empty database. Each request checks its expected status code.
