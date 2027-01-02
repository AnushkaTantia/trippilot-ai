# Deployment and operations

## How it runs on AWS

```mermaid
flowchart LR
    user((User)) -->|HTTPS| caddy
    subgraph EC2[One EC2 server]
        caddy[Caddy] --> web[nginx, web app] --> services[three services]
        services --> data[(MySQL · Kafka · Redis)]
    end
    github[GitHub Actions] -->|images| ghcr[(GitHub registry)] --> EC2
    github -->|deploy through SSM| EC2
    EC2 -->|daily snapshot| ebs[(EBS)]
```

One server with Docker Compose, for the reasons in [ADR-0004](decisions/0004-single-server-deployment.md). There is no SSH
port. Administration goes through AWS Systems Manager.

## First deployment

1. Save the production settings as one encrypted parameter. Start from `.env.example`, use new random values for every
   secret, and remove your local copy afterwards.

   ```bash
   aws ssm put-parameter --name /trippilot/env --type SecureString --value file://production.env
   ```

   Nobody can create an account without emails. Fill in the `MAIL_` lines with the SMTP login of a mail company, and
   set up SPF and DKIM for your domain there, so that the codes do not end up in the spam folder.

   Set `ADMIN_EMAILS` to the address of your own account, and `ALERT_EMAIL` to a mailbox that you read on your phone.

   Set `OPERATOR_NAME` and `CONTACT_EMAIL` too. The policies and the contact page show them, and Indian law asks for a
   person who answers complaints. Read the policies in `frontend/src/pages` and have them checked by a lawyer first.

2. Create the server.

   ```bash
   cd infra/terraform
   terraform init
   terraform apply -var domain=trips.example.com -var github_repository=owner/trippilot-ai -var alert_email=you@example.com
   ```

3. Point the domain's A record to `public_ip`. Caddy gets the certificate by itself. AWS sends two emails to `alert_email`:
   click the link in both, or no alarm arrives. Until the website runs, the alarm "trippilot-website" is on.
4. In the GitHub repository, set the Actions variables `AWS_DEPLOY_ROLE` and `AWS_INSTANCE_ID` from Terraform's output,
   and make the four container packages public after the first build.
5. Push to `main`. CI tests, builds the images and deploys them.

For payments, add a webhook in Razorpay's **test mode** to `https://<domain>/api/v1/webhooks/razorpay`.

## Everyday operations

Open a shell with `aws ssm start-session --target <instance-id>`.

| Task | How |
|---|---|
| Roll back | `sudo trippilot-deploy <older commit>`. Migrations are not undone, so they must stay compatible with the version before |
| Change a setting | Update `/trippilot/env`, then deploy the same commit again |
| See logs | `sudo docker logs trippilot-core-service-1`. Lines are JSON; `requestId` connects those of one request |
| Restore a backup | Create a volume from a snapshot, attach it to a new server and compare the data before switching the address |
| Open the control panel | `aws ssm start-session --target <id> --document-name AWS-StartPortForwardingSession --parameters portNumber=8090,localPortNumber=8090` |

## Monitoring

"Admin area" in the menu of an admin's account shows what is wrong right now, the requests of the last day, and every
mistake of the software. Two things send emails:

| Who tells you | About what |
|---|---|
| TripPilot, to `ALERT_EMAIL` | Many failed or slow requests, a new mistake in the software, payments, emails or messages that wait too long, a provider that does not answer, many AI tokens in a day, a full disk |
| AWS, to `alert_email` | The website does not answer from outside, or the server itself is broken. Both work when TripPilot cannot send anything any more |

The check from outside asks `https://<domain>/api/v1/status` every 30 seconds. It costs about 2 dollars a month.

| Task | How |
|---|---|
| Make somebody an admin, or stop it | Change `ADMIN_EMAILS`, then deploy the same commit again. It counts after 15 minutes at most |
| Help a person | Find them by name, address or PNR. They can see that you looked |
| Answer a message | "Messages", the oldest first. Complaints need an answer within a month |
| Visitors are refused too often | Column "Refused" under the chart. Raise `GUEST_PLANS_PER_HOUR` |
| Look deeper | `GET /actuator/metrics` with the access token of an admin, from the server itself |

## When something is wrong

| Sign | Look at | Do |
|---|---|---|
| Bookings stay in `BOOKING` or `COMPENSATING` | Logs of core-service, health of the simulator | Fix or restart the provider. The saga continues by itself |
| No notifications | `SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL` | If it grows, check Kafka. If not, check notification-service |
| People get no codes for new accounts | Logs of notification-service: "was not sent" | Check the `MAIL_` settings and the mail company. Emails are tried five times within 45 minutes |
| A person sees "This page stopped working" | Admin area, "Problems" | Repair it, deploy, then mark it as repaired |
| Nobody gets the messages of the contact form | Logs of core-service: "CONTACT_EMAIL is not set" | Set it. The messages so far are in the admin area |
| Notifications missing for some trips | Topics ending in `-dlt` | Fix the cause, then send the messages again |
| "Daily AI limit reached" | Table `ai_usage` | Wait until tomorrow, or raise `AI_DAILY_TOKEN_LIMIT` |
| Paid, but still "Waiting for payment" | Razorpay's list of webhook deliveries | Check the webhook secret, then deliver it again |
