# Username Roller Lab

Scripts that shape `UsernameRoller`, which rolls a name for "Choose for me" at sign-up. Dictionaries are themed word lists of one part of speech, in `dictionaries.py`. A template in `templates.py` joins slots, each a literal word or the union of some dictionaries, and a name over `MAX_LENGTH` is drawn again.

```sh
python3 lab.py            # names each template can make within MAX_LENGTH, and the total
python3 lab.py sample 30  # random draws: a template by its share of names, then a random word per slot
```
