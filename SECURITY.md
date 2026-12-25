# Security

Shorts Braker runs with accessibility access, which is a powerful permission.
A bug here can matter more than in an ordinary app.

Report a problem privately through **Security > Report a vulnerability** on the GitHub repository.
Please do not open a public issue for it.
Include the app version, the Android version and the steps to reproduce.

Things we want to hear about:

- any way the app could read, keep or leak screen text
- any way a rule file could do more than its [documented fields](docs/rules.md) allow
- any way the overlay could cover system settings or another app's normal pages
- a tap or drag that lands in the wrong app

Only the latest release gets fixes.
