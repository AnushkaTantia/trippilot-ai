-- One MySQL server, one database per service. Safe to run on every start.
CREATE DATABASE IF NOT EXISTS trippilot;
CREATE DATABASE IF NOT EXISTS trippilot_notifications;
CREATE DATABASE IF NOT EXISTS trippilot_simulator;
GRANT ALL PRIVILEGES ON trippilot.* TO 'trippilot'@'%';
GRANT ALL PRIVILEGES ON trippilot_notifications.* TO 'trippilot'@'%';
GRANT ALL PRIVILEGES ON trippilot_simulator.* TO 'trippilot'@'%';
