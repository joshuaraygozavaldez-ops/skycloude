package main

import (
	"bufio"
	"bytes"
	"context"
	"encoding/json"
	"io"
)

// servir habla el protocolo MCP con la app de Claude: un mensaje JSON por línea.
func servir(in io.Reader, out io.Writer) {
	r := bufio.NewReader(in)
	enc := json.NewEncoder(out)
	enc.SetEscapeHTML(false)
	v := nuevoPiloto(context.Background(), false)
	for {
		linea, err := r.ReadBytes('\n')
		if t := bytes.TrimSpace(linea); len(t) > 0 {
			var m struct {
				ID     json.RawMessage `json:"id"`
				Method string          `json:"method"`
				Params struct {
					Name            string          `json:"name"`
					Arguments       json.RawMessage `json:"arguments"`
					ProtocolVersion string          `json:"protocolVersion"`
				} `json:"params"`
			}
			if e := json.Unmarshal(t, &m); e != nil {
				enc.Encode(obj{"jsonrpc": "2.0", "id": nil, "error": obj{"code": -32700, "message": "JSON inválido"}})
			} else if m.ID != nil && m.Method != "" {
				res := obj{"jsonrpc": "2.0", "id": m.ID}
				switch m.Method {
				case "initialize":
					p := m.Params.ProtocolVersion
					if p != "2024-11-05" && p != "2025-03-26" && p != "2025-06-18" {
						p = "2025-06-18"
					}
					res["result"] = obj{"protocolVersion": p, "capabilities": obj{"tools": obj{}}, "serverInfo": obj{"name": "Skycloude", "title": "Skycloude", "version": version}, "instructions": guia}
				case "ping":
					res["result"] = obj{}
				case "tools/list":
					res["result"] = obj{"tools": herramientas()}
				case "tools/call":
					presente()
					marcar() // cada llamada parte de donde esté el mouse: la persona lo mueve para aprobar
					b, mal, _ := v.usar(m.Params.Name, m.Params.Arguments)
					res["result"] = obj{"content": b, "isError": mal}
				default:
					res["error"] = obj{"code": -32601, "message": "método no disponible"}
				}
				enc.Encode(res)
			}
		}
		if err != nil {
			return
		}
	}
}
