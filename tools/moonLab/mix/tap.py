"""Observable state, the mirror of kampfire's `Tap`."""


class Tap:
    """A value that can be read now, or awaited until it changes."""

    def __init__(self, read):
        self._read = read

    @property
    def now(self):
        return self._read()

    def tap_of(self, transform):
        return Tap(lambda: transform(self.now))


class Store(Tap):
    """A value its owner sets."""

    def __init__(self, value):
        super().__init__(lambda: self._value)
        self._value = value

    def set(self, value):
        self._value = value


def combine(a, b, transform):
    return Tap(lambda: transform(a.now, b.now))


class Messenger:
    """Holds the messages shown to the user, newest last."""

    def __init__(self):
        self.messages = []

    def deliver_success(self, text):
        self.messages.append({"kind": "success", "text": text})

    def deliver_problem(self, text):
        self.messages.append({"kind": "problem", "text": text})
