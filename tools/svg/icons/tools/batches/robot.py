"""The robot: Tabler's `robot`, the mark of an agent beside its name. Its eyes glance to one side, then the other.

Usage: python3 robot.py
"""
import os
import sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..'))
from anim import SVG_DIR
from forge import header, write, FRAME

BODY = [
    '<path d="M6 6a2 2 0 0 1 2 -2h8a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2l0 -4"/>',
    '<path d="M12 2v2"/>',
    '<path d="M9 12v9"/>',
    '<path d="M15 12v9"/>',
    '<path d="M5 16l4 -2"/>',
    '<path d="M15 14l4 2"/>',
    '<path d="M9 18h6"/>',
]
EYES = ['<path d="M10 8v.01"/>', '<path d="M14 8v.01"/>']

GLANCE = ('<animateTransform attributeName="transform" type="translate" '
          'values="0 0;0 0;-1 0;-1 0;1 0;1 0;0 0" keyTimes="0;0.3;0.38;0.54;0.64;0.8;1" dur="4s" '
          'repeatCount="indefinite" calcMode="spline" '
          f'keySplines="{";".join(["0.4 0 0.2 1"] * 6)}"/>')

for variant, width in (('small', 2), ('large', 1), ('very-large', 0.5)):
    write(f'{SVG_DIR}/robot-{variant}.svg', header('robot', width), [FRAME] + BODY + EYES)
write(f'{SVG_DIR}/robot-animated.svg', header('robot', 1, 'animated'),
      [FRAME] + BODY + ['<g>\n    ' + '\n    '.join(EYES + [GLANCE]) + '\n  </g>'])
print('robot')
