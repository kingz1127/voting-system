# Nigerian Political Voting System

A personal, educational microservices voting platform that models Nigerian
election structures: Presidential, Governor, Senate, House of Representatives,
Chairman, and Councillor.

## Status — read this first

- This is **NOT** an official Nigerian election system.
- This is **NOT** affiliated with INEC.
- This is **NOT** connected to NIMC.
- This is **NOT** suitable for legally binding public elections.
- The "App Identity Number" issued by this system is **not** a Nigerian
  National Identification Number. It is issued entirely within this
  application and has no legal standing.

This project is a personal/portfolio/learning exercise. Any real use should
be limited to simulations, non-official association elections (student
unions, cooperatives, clubs), and educational demonstrations.

## Repository layout

    backend/           Spring Boot microservices (Java 17)
    docs/              Design, security, and operational documentation
    .env.example       Environment variable template (added in Batch 10)

The React Native client (`voting-app/`) is added in a later phase.

## Prerequisites

- JDK 17 (`java -version` must report 17.x)
- Maven 3.9+ (`mvn -version`)
- Docker Desktop or equivalent (used from Batch 10 onward)

## Building

From `backend/`:

    mvn -q -DskipTests clean install
    mvn -q test

## Current phase

Phase 1 — `votingapp-common` module.
Full plan: `docs/implementation-roadmap.md` (created in Batch 11).