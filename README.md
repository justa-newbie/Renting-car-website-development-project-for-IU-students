# IUDrive – Car rental website for IU students

Final project for the Web Application Development course (International University – VNU-HCM).
Renters search and book cars, car owners list their cars and handle bookings, and an admin manages everything.

## Features

| Role | What they can do |
|---|---|
| Renter | Search and filter cars, see busy dates, book with or without a driver, apply coupon codes, see and cancel their bookings, edit profile |
| Car owner | Add, edit and remove their own cars (new cars wait for admin approval), confirm / start / complete bookings of their cars |
| Admin | Dashboard, approve and manage cars, manage bookings, coupons, renter and owner accounts (block / unblock) |

The site works in Vietnamese and English, with light and dark mode.

## Tech stack

- **Frontend:** React 19, Vite, Tailwind CSS 4, React Router 7 (`frontend/`)
- **Backend:** Spring Boot (Java 17), Spring Data JPA, Spring Security with session login, BCrypt passwords (`src/`)
- **Database:** MySQL 8 (`Mysql database/car renting.sql`)

```
Browser (React)  →  /api (REST, JSON)  →  Spring Boot: Controller → Service → DAO  →  MySQL
```

## How to run

You need **JDK 17+**, **Node.js 20+** and **MySQL 8**.

### 1. Database

Create the database with the sample data (24 cars, 11 accounts, 46 bookings, 5 coupons).
Run it on an empty server, or drop the old `car_renting` database first:

```bash
mysql -u root -p --default-character-set=utf8mb4 < "Mysql database/car renting.sql"
```

### 2. Backend (port 8080)

Set your MySQL user and password in `src/main/resources/application.properties`
(`spring.datasource.username` / `spring.datasource.password`), then:

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`.

### 3. Frontend (port 5173)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Vite forwards `/api` to the backend on port 8080.

## Demo mode (no backend)

If the frontend cannot reach the backend (for example on a static host like Netlify), it switches to demo mode by itself:

- A strip at the top of the page says the site is in demo mode.
- `frontend/src/services/demo.js` answers the same API calls in the browser, with the same JSON shape as Spring Boot.
- The starting data is a snapshot of the real database (`frontend/src/services/demo-data.json`): 24 cars, 11 accounts, 46 bookings, 5 promo codes. Booking dates move with today's date.
- Changes are saved in the browser's localStorage. The "Reset" button in the strip restores the snapshot.
- The demo accounts below work in demo mode too.

When the backend is running, the site uses the real database and demo mode stays off. Set `VITE_DEMO=true` or `VITE_DEMO=false` to force it.

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Renter | user@demo.com | user123 |
| Car owner | owner@demo.com | owner123 |
| Admin | admin@iudrive.vn | admin123 |

The login page also has buttons that fill these in.

## Main API endpoints

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/logout` | everyone |
| GET | `/api/cars`, `/api/cars/{id}`, `/api/cars/{id}/busy-dates` | everyone |
| POST | `/api/bookings` · GET `/api/bookings/me` · POST `/api/bookings/{id}/cancel` | renter |
| POST | `/api/discounts/check` | logged in |
| GET/POST/PUT/DELETE | `/api/owner/cars`, GET `/api/owner/bookings`, PATCH `/api/owner/bookings/{id}/status` | car owner |
| POST/PUT/DELETE | `/api/cars/**`, GET `/api/bookings`, PATCH `/api/bookings/{id}/status`, `/api/discounts/**`, `/api/renters`, `/api/owners`, `/api/users/{id}/status` | admin |

## Known limitations

- The public Netlify site has no backend, so it runs in demo mode: data is saved per browser, not in MySQL.
- Drivers, reviews, favorites, car comparison, the contact form and the newsletter still keep their data in the browser (localStorage). The backend has endpoints for some of them, but the frontend does not call them yet.
- Payment is not connected to a real gateway: the renter picks a method (cash, bank transfer, MoMo, card) and the payment status is updated by the owner or admin.

## Team (Group 6)

| Member | Part |
|---|---|
| Vũ Quốc Bảo | Frontend, UI/UX |
| Nguyễn Duy Phước | Backend |
| Nguyễn Hữu Thụy | Database, API |
