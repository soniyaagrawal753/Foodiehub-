# Foodiehub-
A full-stack online food ordering platform built using Java, Spring Boot, Thymeleaf, and MySQL, featuring restaurant management, food ordering, secure authentication, Razorpay payments, and WhatsApp order notifications. 

# 🍔 FoodieHub – Online Food Ordering Platform

FoodieHub is a full-stack online food ordering platform developed using Java, Spring Boot, Thymeleaf, and MySQL. It provides a convenient platform for customers to explore restaurants, browse food items, add products to their cart, and place orders online.

The application also includes restaurant management, secure authentication, online payment integration, and WhatsApp order notifications.

## 🚀 Features

- **User Authentication:** Secure registration and login using Spring Security and JWT.
- **Role-Based Access:** Separate access for Admin, Customers, and Restaurant Owners.
- **Restaurant Management:** Manage restaurant details and food listings.
- **Food Management:** Browse and manage food items.
- **Shopping Cart:** Add, update, and remove food items.
- **Order Management:** Place orders and track order details.
- **Online Payments:** Razorpay payment gateway integration.
- **WhatsApp Notifications:** Receive order updates through WhatsApp Cloud API.
- **Chatbot Integration:** AI-powered chatbot functionality.
- **Admin Dashboard:** Manage users, restaurants, food items, and orders.

## 🛠️ Technologies Used

### Backend
- Java 23
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- Maven

### Frontend
- HTML
- CSS
- Thymeleaf

### Database
- MySQL

### APIs & Integrations
- Razorpay Payment Gateway
- WhatsApp Cloud API
- OpenAI API

### Development Tools
- IntelliJ IDEA / VS Code
- MySQL Workbench
- Git & GitHub
- Postman

## 📂 Project Structure

```text
FoodieHub/
│
├── src/
│   ├── main/
│   │   ├── java/com/example/foodiehub/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── enums/
│   │   │   ├── exception/
│   │   │   ├── repository/
│   │   │   ├── service/
│   │   │   └── web/
│   │   │
│   │   └── resources/
│   │       ├── static/
│   │       ├── templates/
│   │       └── application.properties
│   │
│   └── test/
│
├── pom.xml
├── mvnw
├── mvnw.cmd
├── .gitignore
└── README.md
```

## ⚙️ Installation and Setup

### Prerequisites

Make sure you have installed:

- Java JDK 23
- MySQL 8.0 or later
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/soniyaagrawal753/Foodiehub-.git
```

### 2. Navigate to the Project Directory

```bash
cd Foodiehub-
```

### 3. Create MySQL Database

Open MySQL and execute:

```sql
CREATE DATABASE foodiehub;
```

### 4. Configure Environment Variables

Configure the following variables locally:

| Variable | Description |
|---|---|
| DB_URL | MySQL database URL |
| DB_USERNAME | MySQL username |
| DB_PASSWORD | MySQL password |
| JWT_SECRET | JWT signing secret |
| OPENAI_API_KEY | OpenAI API key |
| WHATSAPP_ACCESS_TOKEN | WhatsApp access token |
| WHATSAPP_PHONE_NUMBER_ID | WhatsApp phone number ID |
| WHATSAPP_VERIFY_TOKEN | WhatsApp webhook verification token |
| WHATSAPP_APP_SECRET | Meta app secret |
| RAZORPAY_KEY_ID | Razorpay API key ID |
| RAZORPAY_KEY_SECRET | Razorpay API key secret |
| RAZORPAY_WEBHOOK_SECRET | Razorpay webhook secret |

**Note:** Never upload actual API keys, passwords, or tokens to GitHub.

### 5. Run the Application

On Windows:

```bash
mvnw.cmd spring-boot:run
```

Alternatively, if Maven is installed:

```bash
mvn spring-boot:run
```

### 6. Open in Browser

```text
http://localhost:8080
```

## 🔐 Security

- Spring Security-based authentication.
- JWT-based authorization.
- Role-based access control.
- Sensitive configuration maintained outside the Git repository.
- Webhook signature verification for supported integrations.

## 👩‍💻 Developer

**Soniya Agrawal**

B.Tech – Computer Science and Engineering

GitHub: [soniyaagrawal753](https://github.com/soniyaagrawal753)

---

⭐ If you find this project interesting, consider giving it a star!