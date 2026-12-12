//go:build !windows

package main

// Implémentation factice pour développer et tester le protocole hors Windows.

import (
	"context"
	"fmt"
	"image"
	"image/color"
	"os/exec"
	"time"
)

var fakeCursor = [2]int{100, 100}

func screenRect() (int, int, int, int) { return 0, 0, 2560, 1440 }

func captureScreen(x, y, w, h int) (*image.RGBA, error) {
	img := image.NewRGBA(image.Rect(0, 0, w, h))
	for yy := 0; yy < h; yy++ {
		for xx := 0; xx < w; xx++ {
			img.Set(xx, yy, color.RGBA{uint8((x + xx) / 10), uint8((y + yy) / 6), 128, 255})
		}
	}
	return img, nil
}

func cursorPos() (int, int)                       { return fakeCursor[0], fakeCursor[1] }
func setCursor(x, y int) error                    { fakeCursor = [2]int{x, y}; return nil }
func mouseButton(btn string, down bool) error     { return nil }
func mouseWheel(n int, horizontal bool) error     { return nil }
func keyEvent(k keyCode, down bool) error         { return nil }
func typeText(s string, d time.Duration) error    { return nil }
func foregroundTitle() string                     { return "Fenêtre de test" }
func isAdmin() bool                               { return false }
func shellOpen(target, params, verb string) error { return nil }
func relaunchAsAdmin(exe, params string) error    { return fmt.Errorf("Windows uniquement") }
func startKillSwitch(onKill func()) bool          { return false }

func listWindows() ([]winInfo, error) {
	return []winInfo{{Hwnd: 42, Title: "Test", Process: "test.exe", X: 0, Y: 0, W: 800, H: 600, State: "normale, ACTIVE"}}, nil
}

func windowAction(h uintptr, act string, x, y, w, ht int) error { return nil }

func runShell(shell, command string, timeout time.Duration, cwd string) (string, int, error) {
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	cmd := exec.CommandContext(ctx, "sh", "-c", command)
	cmd.Dir = cwd
	out, err := cmd.CombinedOutput()
	code := 0
	if cmd.ProcessState != nil {
		code = cmd.ProcessState.ExitCode()
	}
	if _, ok := err.(*exec.ExitError); ok {
		err = nil
	}
	return string(out), code, err
}

func setConsoleTitle(t string) {}
