package main

import "fmt"

// Code de touche virtuelle Windows (VK_*) et indicateur « touche étendue ».
type keyCode struct {
	vk  uint16
	ext bool
}

var keyNames = map[string]keyCode{
	"ctrl": {0x11, false}, "control": {0x11, false}, "lctrl": {0xA2, false}, "rctrl": {0xA3, true},
	"alt": {0x12, false}, "lalt": {0xA4, false}, "ralt": {0xA5, true}, "altgr": {0xA5, true},
	"shift": {0x10, false}, "lshift": {0xA0, false}, "rshift": {0xA1, false},
	"win": {0x5B, true}, "windows": {0x5B, true}, "super": {0x5B, true}, "cmd": {0x5B, true}, "meta": {0x5B, true}, "rwin": {0x5C, true},
	"enter": {0x0D, false}, "return": {0x0D, false}, "entree": {0x0D, false},
	"esc": {0x1B, false}, "escape": {0x1B, false}, "echap": {0x1B, false},
	"tab": {0x09, false}, "space": {0x20, false}, "espace": {0x20, false},
	"backspace": {0x08, false}, "back": {0x08, false},
	"delete": {0x2E, true}, "del": {0x2E, true}, "suppr": {0x2E, true},
	"insert": {0x2D, true}, "ins": {0x2D, true},
	"home": {0x24, true}, "end": {0x23, true}, "fin": {0x23, true},
	"pageup": {0x21, true}, "pgup": {0x21, true}, "pagedown": {0x22, true}, "pgdn": {0x22, true},
	"up": {0x26, true}, "down": {0x28, true}, "left": {0x25, true}, "right": {0x27, true},
	"haut": {0x26, true}, "bas": {0x28, true}, "gauche": {0x25, true}, "droite": {0x27, true},
	"printscreen": {0x2C, true}, "prtsc": {0x2C, true}, "pause": {0x13, false},
	"capslock": {0x14, false}, "numlock": {0x90, true}, "scrolllock": {0x91, false},
	"apps": {0x5D, true}, "menu": {0x5D, true}, "contextmenu": {0x5D, true},
	"volumeup": {0xAF, true}, "volumedown": {0xAE, true}, "mute": {0xAD, true}, "volumemute": {0xAD, true},
	"playpause": {0xB3, true}, "play": {0xB3, true}, "nexttrack": {0xB0, true}, "prevtrack": {0xB1, true}, "stop": {0xB2, true},
	"browserback": {0xA6, true}, "browserforward": {0xA7, true},
	"plus": {0xBB, false}, "minus": {0xBD, false}, "comma": {0xBC, false}, "period": {0xBE, false},
	"numpad0": {0x60, false}, "numpad1": {0x61, false}, "numpad2": {0x62, false}, "numpad3": {0x63, false}, "numpad4": {0x64, false},
	"numpad5": {0x65, false}, "numpad6": {0x66, false}, "numpad7": {0x67, false}, "numpad8": {0x68, false}, "numpad9": {0x69, false},
	"multiply": {0x6A, false}, "add": {0x6B, false}, "subtract": {0x6D, false}, "decimal": {0x6E, false}, "divide": {0x6F, true},
}

func init() {
	for i := 1; i <= 24; i++ {
		keyNames[fmt.Sprintf("f%d", i)] = keyCode{uint16(0x70 + i - 1), false}
	}
}

func keyByName(n string) (keyCode, bool) {
	if k, ok := keyNames[n]; ok {
		return k, true
	}
	if len(n) == 1 {
		c := n[0]
		if c >= 'a' && c <= 'z' {
			return keyCode{uint16(c - 'a' + 'A'), false}, true
		}
		if c >= '0' && c <= '9' {
			return keyCode{uint16(c), false}, true
		}
		switch c {
		case '-':
			return keyNames["minus"], true
		case '=':
			return keyNames["plus"], true
		case ',':
			return keyNames["comma"], true
		case '.':
			return keyNames["period"], true
		}
	}
	return keyCode{}, false
}
