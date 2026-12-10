# Arogya Setu

### AI-Powered Rural Healthcare Platform

Arogya Setu is a full-stack healthcare platform designed to improve rural healthcare accessibility by connecting patients, doctors, and administrators through digital healthcare services and AI-powered assistance.

<p align="center">
  <a href="https://arogya-setu-web.onrender.com/login">Live Demo</a> ·
  <a href="https://github.com/Kavish-Paraswar/Arogya_setu">GitHub Repository</a>
</p>

## Features

- Role-based authentication for patients, doctors, and administrators.
- Village-wise doctor discovery and appointment scheduling.
- Digital medical records and prescriptions.
- AI-powered symptom assistance and clinical documentation.
- Prescription OCR and multilingual voice interaction.
- Admin dashboard and healthcare reports.

## Tech Stack

**Frontend**
- React.js 18
- Vite
- Tailwind CSS
- React Router
- Axios
- Lucide React

**Backend**
- Java 17
- Spring Boot 3
- Spring MVC
- Spring Data JPA
- Hibernate
- Spring Security
- JWT Authentication
- BCrypt

**Database**
- MySQL

**AI & Machine Learning**
- Python 3.11+
- FastAPI
- Google Gemini API
- Sentence Transformers
- FAISS
- Tesseract OCR
- Faster Whisper

**Tools & Deployment**
- Maven
- Git & GitHub
- Render

## System Architecture

```text
             React Frontend
                   |
                REST APIs
                   |
             Spring Boot
                   |
              MySQL DB
                   |
              FastAPI AI
                   |
          Google Gemini / ML
```

## Project Structure

```text
Arogya_Setu/
│
├── frontend/
│   └── src/
│       ├── api/
│       ├── components/
│       ├── pages/
│       ├── layouts/
│       └── state/
│
├── backend-springboot/
│   └── src/
│       ├── controller/
│       ├── service/
│       ├── repository/
│       ├── entity/
│       ├── security/
│       └── dto/
│
├── ai-service/
│   └── app/
│       ├── routes/
│       ├── services/
│       ├── prompts/
│       ├── schemas/
│       └── core/
│
├── docs/
│
└── README.md
```

## Getting Started

### Prerequisites

- Java 17+
- Node.js 22.12+
- Python 3.11+
- Maven
- MySQL
- Gemini API Key
- Tesseract OCR

### 1. Clone the Repository

```bash
git clone https://github.com/Kavish-Paraswar/Arogya_setu.git
cd Arogya_setu
```

### 2. Setup Database

Create the MySQL database:

```sql
CREATE DATABASE arogya_rural;
```

### 3. Start Backend

```bash
cd backend-springboot
```

Configure database credentials and JWT secret in the local application properties file.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Backend runs at `http://localhost:5001`.

### 4. Start Frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend runs at `http://localhost:5173`.

### 5. Start AI Service

```bash
cd ai-service
python -m venv .venv
```

Activate the virtual environment and install dependencies:

```bash
pip install -r requirements.txt
```

Configure the Gemini API key in `.env`:

```env
GEMINI_API_KEY=your_api_key
GEMINI_MODEL=gemini-3.7-flash
```

Start FastAPI:

```bash
uvicorn app.main:app --reload --port 8000
```

AI service runs at `http://localhost:8000`.

## Testing

**Backend Tests**
```bash
cd backend-springboot
mvn test
```

**Frontend Build**
```bash
cd frontend
npm run build
```

**AI Service Validation**
```bash
cd ai-service
python -m compileall app
```

## Security

- JWT-based authentication.
- BCrypt password hashing.
- Role-based access control.
- Protected REST APIs.
- Patient and doctor data access restrictions.
- AI-generated medical content requires human review.

## Deployment

The application is deployed using **Render**, with deployment configuration available in `render.yaml`.

- Frontend: React application.
- Backend: Spring Boot REST API.
- AI Service: FastAPI microservice.

## Project Links

| Resource | Link |
|---|---|
| Live Application | [Arogya Setu](https://arogya-setu-web.onrender.com/login) |
| Source Code | [GitHub Repository](https://github.com/Kavish-Paraswar/Arogya_setu) |

---

**Arogya Setu** — Bridging the gap between rural communities and accessible healthcare.
