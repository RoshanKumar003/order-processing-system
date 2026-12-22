

\# Order Processing System



A full-stack Order Processing System built using Java, Spring Boot, React and MySQL. The application manages products, inventory, customer orders, simulated payments and order cancellation.



The project focuses on backend reliability, concurrency control, database consistency and duplicate request prevention.



\## Features



\- Product and inventory management

\- Order creation with stock validation

\- Payment success and failure simulation

\- Order cancellation and stock restoration

\- Search orders by ID

\- Server-side pagination

\- Order status filtering

\- Newest and oldest order sorting

\- Pessimistic locking for concurrency control

\- Idempotency for duplicate request prevention

\- Global exception handling

\- Environment-based database credentials

\- Unit and integration tests

\- React-based order management dashboard



\## Tech Stack



| Layer | Technology |

|-------|------------|

| Backend | Java 21, Spring Boot |

| Frontend | React, Vite, CSS |

| Database | MySQL |

| ORM | Spring Data JPA, Hibernate |

| API | REST API |

| Build Tool | Maven |

| Testing | JUnit, Postman |

| Version Control | Git, GitHub |



\## System Architecture



```text

React Frontend

&#x20;     |

&#x20;     | HTTP / REST API

&#x20;     v

Spring Boot Controllers

&#x20;     |

&#x20;     v

Service Layer

&#x20;     |

&#x20;     v

Repository Layer

&#x20;     |

&#x20;     v

MySQL Database

```



\## Project Structure



```text

order-processing-system/

├── backend/

│   ├── src/

│   │   ├── main/

│   │   │   ├── java/

│   │   │   │   ├── config/

│   │   │   │   ├── controller/

│   │   │   │   ├── dto/

│   │   │   │   ├── entity/

│   │   │   │   ├── exception/

│   │   │   │   ├── repository/

│   │   │   │   └── service/

│   │   │   └── resources/

│   │   └── test/

│   └── pom.xml

├── frontend/

│   ├── src/

│   ├── public/

│   └── package.json

├── .gitignore

└── README.md

```



\## Advanced Backend Concepts



\### 1. Pessimistic Locking



Database-level locking helps prevent race conditions when multiple customers attempt to order the same product simultaneously.



It ensures that concurrent transactions do not incorrectly update available stock.



\### 2. Idempotency



Each order creation request uses an Idempotency-Key.



Repeated requests with the same key and matching payload return the existing order instead of creating duplicate orders.



Request fingerprinting helps detect conflicting payloads submitted with the same key.



\### 3. Transaction Management



Spring transaction management helps maintain database consistency during order creation, inventory updates, payment processing and cancellation.



\### 4. Global Exception Handling



Centralized exception handling provides structured error responses for invalid requests, insufficient stock and other application errors.



\### 5. Pagination, Sorting and Filtering



Order records are retrieved using server-side pagination, sorting and status-based filtering through Spring Data JPA.



\## Order Lifecycle



```text

&#x20;             Order Created

&#x20;                   |

&#x20;                   v

&#x20;           PENDING\_PAYMENT

&#x20;             /     |     \\

&#x20;            /      |      \\

&#x20;           v       v       v

&#x20;         PAID   PAYMENT   CANCELLED

&#x20;                 FAILED

```



\## REST API Endpoints



| Method | Endpoint | Description |

|--------|----------|-------------|

| GET | /api/products | Retrieve products |

| GET | /api/products/{id} | Retrieve product by ID |

| POST | /api/products | Create a product |

| POST | /api/orders | Create an order |

| GET | /api/orders | Retrieve orders |

| GET | /api/orders/{id} | Retrieve order details |

| POST | /api/orders/{id}/payment | Simulate payment |

| POST | /api/orders/{id}/cancel | Cancel an order |



\### Example Order Creation Request



Endpoint:



POST /api/orders



Headers:



Content-Type: application/json



Idempotency-Key: unique-request-id



Request body:



```json

{

&#x20; "items": \[

&#x20;   {

&#x20;     "productId": 1,

&#x20;     "quantity": 2

&#x20;   }

&#x20; ]

}

```



\### Pagination and Filtering Example



```text

GET /api/orders?page=0\&size=5\&sortBy=createdAt\&direction=desc\&status=PAID

```



\## Getting Started



\### Prerequisites



\- Java 21

\- MySQL

\- Node.js and npm

\- Git



\### 1. Clone the Repository



```bash

git clone https://github.com/RoshanKumar003/order-processing-system.git

cd order-processing-system

```



\### 2. Configure MySQL



Create a database:



```sql

CREATE DATABASE order\_processing\_db;

```



Configure the following environment variables:



\- DB\_USERNAME

\- DB\_PASSWORD



Optionally configure DB\_URL for a different database connection.



Database credentials are not hardcoded in the source code.



\### 3. Start the Backend



On Windows PowerShell:



```powershell

cd backend

.\\mvnw.cmd spring-boot:run

```



Backend URL:



http://localhost:8082



\### 4. Start the Frontend



Open another terminal from the repository root:



```powershell

cd frontend

npm.cmd ci

npm.cmd run dev

```



Frontend URL:



http://localhost:5173



\## Testing



The project includes tests covering areas such as:



\- Order service logic

\- Repository integration

\- Application integration

\- Concurrent order requests



REST API endpoints can also be tested using Postman.



\## Future Improvements



\- JWT-based authentication and authorization

\- Real payment gateway integration

\- Docker containerization

\- Email notifications

\- Cloud deployment

\- Advanced analytics dashboard

\- CI/CD pipeline



\## Author



Roshan Kumar



B.Tech Computer Science and Engineering (AI \& ML)



Aspiring Java Backend and Software Developer



GitHub: https://github.com/RoshanKumar003



