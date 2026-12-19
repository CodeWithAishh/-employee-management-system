# Employee Management System

A local employee directory built with Java, HTML, CSS and JavaScript. Search by name, email or job title, filter by department and employment status, and add, edit or delete employee records. The dashboard counts all employees, active employees and employees on leave.

## Run locally

Install a JDK (Java 17 or newer). Open a terminal in the folder containing Directory.java and run

```sh
java Directory.java
```

Open http://127.0.0.1:8081 in your browser. Press Ctrl+C in the terminal to stop the server. No Maven, npm or database setup is required.

## Try it

1. Filter by Engineering. Two sample employees should appear.
2. Add a fictional employee with a unique email. Try adding the same email again to see validation.
3. Edit the job title, restart the server and search for the new title.
4. Delete the test record and confirm the prompt.

## How it works

Directory.java serves the page and a small HTTP API using the JDK HTTP server. The interface sends URL-encoded form data with the X-Directory header set to 1 on writes.

| Method | Path | Result |
| --- | --- | --- |
| GET | /api/employees | JSON array of employees |
| POST | /api/employees | Create an employee |
| PUT | /api/employees/{id} | Update an employee |
| DELETE | /api/employees/{id} | Remove an employee |

The server checks required fields, email format, unique emails and allowed statuses. It loads fictional examples from sample.tsv on first use. Changes are saved to data/employees.tsv using an atomic file replacement. Git ignores the data directory.

## Tests

Stop the server and run `python3 test.py` from the project folder. The tests use Python's standard library and a temporary copy of the app. They check the homepage, CRUD operations, invalid and duplicate emails, missing records and persistence across a restart.

## Scope

This single-user portfolio demo listens on the local computer. It stores records in plain text and has no login or access roles. Use fictional data only. Keep the data folder out of uploads.
