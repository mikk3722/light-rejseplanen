# Privacy

Rejseplan has no accounts, no ads, no analytics and no tracking. The developer receives no data.

**What stays on the phone:** your favourites, your recent trips and places, and the language you chose.

**What leaves the phone:** when you search, open or refresh something, the tool asks
[Transitous](https://transitous.org), a volunteer-run journey planner, over an encrypted connection.
The request holds only what is needed to answer it:

- what you typed when searching for a place
- the stops or addresses you travel between, and the time you chose
- the stop or ride you opened
- your position, to within about ten metres, but only for a trip where you chose "My location"
- the language you chose, and the name and version of the tool

The tool reads the phone's location only if you allow it in LightOS, and only while it looks up a trip from
"My location". The position is not saved on the phone; a favourite only remembers that it starts where you
are. The tool asks for nothing in the background.

Like any server, Transitous also sees your IP address. By
[its own privacy policy](https://transitous.org/privacy/) it logs the IP address, the time and the request
for up to 2 days, and then deletes them.

Questions: [open an issue](https://github.com/mikk3722/light-rejseplanen/issues).
