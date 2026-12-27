# NURO

A desktop bank built with JavaFX and PostgreSQL. Customers pay each other by payee address, save towards goals and see where their money goes. Administrators run the desk.

![Customer overview with balance, latest transactions and the send money form](docs/overview.png)

## Run it

You need Java 21 and Docker.

```bash
git clone https://github.com/paladin-2024/NUR0.git
cd NUR0
docker compose up -d --wait
NURO_DEMO=1 ./mvnw javafx:run
```

The first sign-in fills the empty database with a demo bank. Every demo password is `nuro-demo`.

| Sign in as | Account type | What you will see |
|---|---|---|
| `@amina` | Customer | Three accounts, six months of history, goals, requests and standing orders |
| `@joel`, `@sarah`, `@kivucoffee` | Customer | The other side of her payments |
| `@admin` | Administrator | The whole bank |

To start with an empty bank instead, set a password for its first administrator. The address is `@admin`.

```bash
NURO_ADMIN_PASSWORD='choose-your-own' ./mvnw javafx:run
```

## What it does

**Customers**

- Send money by payee address, with a category and a note
- Move money between personal, business and savings accounts
- Put money aside for goals
- Ask someone for money, and pay or decline when they ask you
- Set up standing orders that repeat every week or month
- See six months of money in and out, and save a statement as CSV

**Administrators**

- See what the bank holds and what moved each week
- Add clients, open accounts for them and reset passwords
- Take cash deposits and pay cash out
- Freeze an account, so that money can come in but not leave
- Search every movement in the bank

| | |
|---|---|
| ![Insights](docs/insights.png) | ![Goals](docs/goals.png) |
| ![Bank overview](docs/bank.png) | ![Sign in](docs/sign-in.png) |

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
- `resources/db/schema.sql` runs on every launch and only adds what is missing.

NURO is a simulation. The app connects straight to the database, so anyone with the database password can go around its rules. Put a server in between before using anything like this with real money. Standing orders go out when somebody signs in, not at a set hour.

## Tests

```bash
docker compose up -d --wait
./mvnw test
```

The tests use the real database, each in a schema of its own that is dropped afterwards. One of them works through the main screens as both roles and leaves pictures in `target/screens`. It needs a display.

## Contributing

`main` is the release and `dev` is staging. Branch from `dev` (`feat/...`, `fix/...`, `chore/...`), then open a pull request back into `dev`.

## Credits

Icons by [Heroicons](https://heroicons.com) (MIT). 3D art from [3dicons.co](https://3dicons.co) (CC0), recoloured. Set in [IBM Plex Sans](https://github.com/IBM/plex) (OFL). NURO itself is under the [MIT license](LICENSE).
