# Train timetable

`src/main/resources/timetable` has 1,910 long-distance trains with their real names, numbers, stops, times and classes.

| | |
|---|---|
| Source | [datameet/railways](https://github.com/datameet/railways), licence CC0, last changed in August 2016 |
| `stations.csv` | code, name, latitude, longitude |
| `trains.csv` | number, name, type, classes, and for each stop `code:arrival:departure:kilometres`. Times are minutes from midnight of the first day |

What it cannot tell:

- on which days a train runs,
- what changed since 2016: some times, new trains such as Vande Bharat, and trains that no longer run.

That is why every train in a plan has a link to check it, and why the plan says so.

## Making the files again

Download `stations.json`, `trains.json` and `schedules.json` from the source, then:

```bash
python timetable/build.py <folder with the three files>
```

The script leaves out local trains and trains whose data cannot be right, and uses the names that towns and stations have
today. `TimetableTest` checks the result.

## A newer timetable

Indian Railways publishes "Trains at a Glance" every year. Its
[terms](https://rb.indianrailways.gov.in/policies/terms-of-use) ask for permission by email before the material is used.
With the permission, a second script can write the same two files, and nothing else has to change.
