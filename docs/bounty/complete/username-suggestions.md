# Username Suggestions

"Choose for me" at sign-up suggests a random username. Today it always answers "TheWholeEnchilada".

## At Hand

- `UserCreator.generateUsername` (web and compose) calls `UserApi.GenerateUsername`, which returns `SessionService.generateUsername()`.
- `StarSessionDao.generateUsername` joins `getAdjective()` and `getNoun()`, which each return a fixed word.
- `SessionService.checkUsernameExists` tells whether a name is taken.
- `Username.MIN_LENGTH` and `MAX_LENGTH` bound the length, and `_agent` and `_daemon` are reserved endings.

## Shape

- A list of adjectives and a list of nouns, in the spirit of Streetlight, and joined as `CuriousLantern`.
- A name that is taken, or too long, is drawn again. After a few tries a number is added.
- Pressing the button again gives another name.

## Reefs

- Any adjective may meet any noun, so each list is read with the other in mind.
- The endpoint is open to signed-out users and each call reads the database, so it wants a rate limit.
- A suggested name is not held, and can be taken before the form is sent. Sign-up already refuses it then.

## Questions

1. Which flavor of words? Recommendation: music, night sky and city streets, since they suit the name of the site. The navigator edits the lists.
2. How many? Recommendation: about 100 of each, for 10,000 names before any number is needed.
