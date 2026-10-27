# Super Admin bootstrap

The first SUPER_ADMIN account is created by
`SuperAdminBootstrapSeeder` on auth-service startup, subject to four
conditions:

1. No account with `loginId = "superadmin"` exists.
2. `SUPER_ADMIN_BOOTSTRAP_PASSWORD` is set in the environment.
3. `SUPER_ADMIN_EMAIL` is set in the environment.
4. `SUPER_ADMIN_BOOTSTRAP_PASSWORD` is at least 12 characters.

If any condition is unmet, the seeder logs a loud warning and the
service starts without a Super Admin. All admin endpoints return 403
until a Super Admin is created.

## Creating a Super Admin

1. Add to `backend/.env`:

```dotenv
SUPER_ADMIN_BOOTSTRAP_PASSWORD=<openssl rand -base64 24>
SUPER_ADMIN_EMAIL=admin@your-domain.com