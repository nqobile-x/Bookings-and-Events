-- Local and test databases only. On a real host, make the same two roles with strong passwords.
-- booking_owner changes the tables. booking_app is what the running app signs in as: it owns
-- nothing, can't delete bookings, and row level security applies to it.
CREATE ROLE booking_owner LOGIN PASSWORD 'local-only';
CREATE ROLE booking_app LOGIN PASSWORD 'local-only';
CREATE DATABASE bookings OWNER booking_owner;
