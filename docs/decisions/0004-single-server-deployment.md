# ADR-0004: Deploy to a Single Server

- Status: Accepted
- Date: 2026-12-24

## Context

The public environment is a demo with few users and a small budget. The managed setup (ECS, RDS, MSK, ElastiCache and a
load balancer) costs many times more than one server, mostly for Kafka and for being always on in several zones.

## Decision

One EC2 server runs the same Docker Compose stack as local development, with Caddy for HTTPS. Terraform creates it and
GitHub Actions deploys to it.

## Alternatives Considered

- **ECS with managed data services.** The right choice for real traffic. The services are ready for it: they keep no state
  in memory that matters, take their settings from the environment, and report their health.
- **Kubernetes.** Its own operation would be more work than the application's.

## Consequences

- Low, predictable cost, with a budget alarm.
- If the server fails, TripPilot is down until it is replaced, and up to a day of data can be lost.
- A deployment restarts services and interrupts them for a short time.
- Before real customers use it, the database moves to RDS first, then the services to ECS.
