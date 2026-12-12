//go:build !windows

package main

import (
	"errors"
	"fmt"
	"os"
	"os/exec"
	"os/signal"
)

func platformPreStart(args []string) bool { return false }

func runUI(url string, s *server) {
	fmt.Println("Interface :", url)
	c := make(chan os.Signal, 1)
	signal.Notify(c, os.Interrupt)
	<-c
}

func openPath(p string, sel bool) error { return exec.Command("xdg-open", p).Start() }
func pickFolder(start string) string   { return "" }
func pickTorrentFiles() []string        { return nil }
func isAssociated() bool                { return false }
func associate() error                  { return errors.New("disponible uniquement sous Windows") }
func fatal(f string, a ...any)          { fmt.Fprintf(os.Stderr, f+"\n", a...); os.Exit(1) }

func redirectStderr(f *os.File) {}
