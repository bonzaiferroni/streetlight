# Username Roller Lab

Scripts that shape `UsernameRoller`, which rolls a name for "Choose for me" at sign-up. Dictionaries are themed word lists of one part of speech, in `dictionaries.py`. A template in `templates.py` joins slots, each a literal word or the union of some dictionaries, and a name over `MAX_LENGTH` is drawn again. `RESERVE_TEMPLATES` holds the denser templates, which are not drawn until the drawn ones run short of free names.

```sh
python3 lab.py            # names each template can make within MAX_LENGTH, drawn and reserve
python3 lab.py sample 30  # random draws: a template by its share of names, then a random word per slot
```
