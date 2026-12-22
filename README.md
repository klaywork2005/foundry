# Foundry

Foundry is an inventory, production and sales management application for a 3D printing business. The current prototype lets you explore the order workflow with sample data. Open order **#1048** to see a complete example, including the print plan, shipment and packing slip.

## Technology stack and prerequisites

| Area | Tools |
| --- | --- |
| Backend | JDK 27, Spring Boot 4.2.1, Spring Web MVC |
| Frontend | Angular 22, TypeScript 6, SCSS, Vitest |
| Local development | Git, Node.js 26.x and npm 12.2.3 |

Use a JDK with both `java` and `javac` on your PATH. If you set `JAVA_HOME`, point it at the JDK directory. The Maven Wrapper downloads Maven 3.10.2. The frontend installs its own Angular CLI. The first build needs internet access for dependencies. No database or marketplace credentials are required.

## Repository structure

| Path | Contents |
| --- | --- |
| `backend/` | Spring Boot application, Maven Wrapper and backend tests |
| `frontend/src/app/` | Angular routes, sidebar, dashboard, order components and tests |
| `order-previews/` | Standalone HTML and CSS previews, separate from the Angular app |

## Getting started

The commands below use Windows PowerShell. On macOS or Linux, use `./mvnw` in place of `.\mvnw.cmd`.

### Clone the repository

```powershell
git clone https://github.com/klaywork2005/foundry.git
Set-Location foundry
```

Start each of the next two terminals in the repository root. The two applications run independently.

### Backend setup

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Look for `Started BackendApplication` and Tomcat on port 8080. The root URL [localhost:8080](http://localhost:8080/) currently returns HTTP 404 because no controller handles that path.

### Frontend setup

```powershell
Set-Location frontend
npm ci
npm start
```

Open [localhost:4200](http://localhost:4200/) and select **Orders**. The root redirects to the dashboard. Select an order number, then follow the links to its fulfillment pages. Use Ctrl+C in each terminal to stop its server.

## Running tests

From `backend/`, run the Spring Boot application context test.

```powershell
.\mvnw.cmd test
```

From `frontend/`, run the component and routing tests once.

```powershell
npm test -- --watch=false
```

## Building the application

From `backend/`, build the executable JAR. The second command starts the packaged server, so stop any other instance on port 8080 first.

```powershell
.\mvnw.cmd clean package
java -jar .\target\backend-0.0.1-SNAPSHOT.jar
```

From `frontend/`, create the production bundle in `dist/frontend/browser/`.

```powershell
npm run build
```

## Application architecture and current features

Angular Router keeps the sidebar visible as you move between the dashboard, order list and order pages. The frontend reads sample orders from `frontend/src/app/features/orders/orders.ts`. Only #1048 has full fulfillment details. The new order page is a preview. Saving, syncing, printing and confirming shipments are disabled.

The Spring Boot application starts separately. The frontend does not call a live backend API yet.

## Planned features

- Estimate production costs from materials, machine time and labor.
- Persist products, inventory and orders in MariaDB.
- Connect Angular to authenticated Spring REST endpoints.
