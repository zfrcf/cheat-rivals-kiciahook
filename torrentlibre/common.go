package main

import (
	"errors"
	"io"
	"os"
)

func readFileLimited(p string) ([]byte, error) {
	f, err := os.Open(p)
	if err != nil {
		return nil, err
	}
	defer f.Close()
	b, err := io.ReadAll(io.LimitReader(f, 50<<20+1))
	if len(b) > 50<<20 {
		return nil, errors.New("fichier trop gros")
	}
	return b, err
}
