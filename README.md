# NURO

[![Test](https://github.com/paladin-2024/NUR0/actions/workflows/test.yml/badge.svg?branch=dev)](https://github.com/paladin-2024/NUR0/actions/workflows/test.yml)

A desktop bank built with JavaFX and PostgreSQL. Customers pay each other by payee address, save towards goals and see where their money goes. Administrators run the desk.

![Customer overview with balance, latest transactions and the send money form](docs/overview.png)

## Run it

You need Java 21 and Docker.

```bash
git clone --branch dev https://github.com/paladin-2024/NUR0.git
cd NUR0
docker compose up -d --wait
NURO_DEMO=1 ./mvnw javafx:run
```

`dev` has the newest work. The first sign-in fills the empty database with a demo bank. Every demo password is `nuro-demo`.

| Sign in as | Account type | What you will see |
|---|---|---|
| `@amina` | Customer | Three accounts, six months of history, goals, requests and standing orders |
| `@joel`, `@sarah`, `@kivucoffee` | Customer | The other side of her payments |
| `@admin` | Administrator | The whole bank |

Set **Account type** to match before you sign in. To see both sides of a payment, send money from `@amina` to `@joel`, then sign in as `@joel`.

To start with an empty bank instead, set a password for its first administrator. The address is `@admin`.

```bash
NURO_ADMIN_PASSWORD='choose-your-own' ./mvnw javafx:run
```

Both variables only matter while the database is empty. To keep a second bank next to the first, give it a database of its own:

```bash
docker compose exec db createdb -U nuro nuro_demo
NURO_DEMO=1 NURO_DB_URL=jdbc:postgresql://localhost:5434/nuro_demo ./mvnw javafx:run
```

## What it does

**Customers**

- Send money by payee address, with a category and a note
- Move money between personal, business and savings accounts
- Put money aside for goals
- Ask someone for money, and pay or decline when they ask you
- Set up standing orders that repeat every week or month
- See six months of money in and out, what it went on and who you pay most
- Search your transactions and save them as CSV

**Administrators**

- See what the bank holds, what moved each week and which accounts are frozen
- Add clients, open accounts for them and reset passwords
- Take cash deposits and pay cash out
- Freeze an account, so that money can come in but not leave
- Search the latest 500 movements in the bank

**Safety**

- Five wrong passwords in a row lock the user out for 15 minutes, or until an administrator resets the password
- Passwords are stored as salted PBKDF2 hashes, and anyone can change their own from Profile
- Nobody can spend more than an account holds, even from two windows at once

## Screens

### Customers

| | |
|---|---|
| **Sign in**<br>![Sign-in page with account type, payee address and password](docs/sign-in.png) | **Transactions**<br>![Searchable list of transactions with a Save as CSV button](docs/transactions.png) |
| **Accounts**<br>![Three accounts with their balances and a form to move money between them](docs/accounts.png) | **Goals**<br>![Two savings goals with progress bars and a form to put money aside](docs/goals.png) |
| **Requests**<br>![Requests waiting for an answer, requests sent and a form to ask for money](docs/requests.png) | **Standing orders**<br>![Repeating payments with their next dates and a form to set one up](docs/standing-orders.png) |
| **Insights**<br>![Six-month chart of money in and out, spending by category and people paid most](docs/insights.png) | **Profile**<br>![Name, payee address and a form to change the password](docs/profile.png) |

### Administrators

| | |
|---|---|
| **Overview**<br>![What the bank holds, a weekly chart of payments and frozen accounts](docs/bank.png) | **Activity**<br>![Searchable log of money moving through the bank](docs/activity.png) |
| **Clients**<br>![Table of clients with the balance of each account](docs/clients.png) | **Client**<br>![One client with buttons to freeze accounts, open accounts and reset the password](docs/client.png) |
| **New client**<br>![Form to add a client and choose which accounts to open](docs/new-client.png) | **Cash desk**<br>![Form to deposit or pay out cash](docs/cash-desk.png) |

## Settings

| Variable | Default | Purpose |
|---|---|---|
| `NURO_DB_URL` | `jdbc:postgresql://localhost:5434/nuro` | Which database to use |
| `NURO_DB_USER` | `nuro` | Database user |
| `NURO_DB_PASSWORD` | `nuro` | Database password, also read by `compose.yaml` |
| `NURO_DEMO` | | `1` fills an empty database with the demo bank |
| `NURO_ADMIN_PASSWORD` | | Creates `@admin` in an empty database |

## How it is built

- `Models` holds the bank. Each payment is one database transaction that locks the accounts it touches.
- `Controllers` and `resources/fxml` hold one pair of files per screen.
- `Views` holds the shared pieces, such as icons, list rows and charts.
- `resources/db/schema.sql` runs at every sign-in and only adds what is missing.

NURO is a simulation. The app connects straight to the database, so anyone with the database password can go around its rules. Put a server in between before using anything like this with real money. Standing orders go out when somebody signs in, not at a set hour.

## Tests

```bash
docker compose up -d --wait
./mvnw test
```

The tests use the real database, each in a schema of its own that is dropped afterwards. One of them works through the main screens as both roles and leaves pictures in `target/screens`. It needs a display and is skipped without one.

GitHub runs the same tests on every pull request and keeps the pictures with each run.

## Contributing

`main` is the release and `dev` is staging. Branch from `dev` (`feat/...`, `fix/...`, `chore/...`), then open a pull request back into `dev`.

## Credits

Icons by [Heroicons](https://heroicons.com) (MIT). 3D art from [3dicons.co](https://3dicons.co) (CC0), recoloured. Set in [IBM Plex Sans](https://github.com/IBM/plex) (OFL). NURO itself is under the [MIT license](LICENSE).
