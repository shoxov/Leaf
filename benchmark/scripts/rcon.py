import socket, struct, sys, time, os

class Rcon:
    def __init__(self, host='127.0.0.1', port=None, password='benchpass', timeout=15):
        port = int(os.environ.get('RCON_PORT', port or 25575))
        self.sock = socket.create_connection((host, port), timeout=timeout)
        self.sock.settimeout(timeout)
        self.rid = 1
        self._send(3, password)
        self._recv()
    def _send(self, typ, payload):
        data = payload.encode('utf-8') + b'\x00\x00'
        packet = struct.pack('<ii', self.rid, typ) + data
        self.sock.sendall(struct.pack('<i', len(packet)) + packet)
    def _recv(self):
        raw_len = self._read_exact(4)
        if not raw_len:
            raise EOFError('rcon closed')
        n = struct.unpack('<i', raw_len)[0]
        body = self._read_exact(n)
        rid, typ = struct.unpack('<ii', body[:8])
        return rid, typ, body[8:-2].decode('utf-8', errors='replace')
    def _read_exact(self, n):
        buf = b''
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                break
            buf += chunk
        return buf
    def command(self, cmd):
        self.rid += 1
        self._send(2, cmd)
        out = []
        deadline = time.time() + 20
        while time.time() < deadline:
            rid, typ, payload = self._recv()
            out.append(payload)
            # Commands generally return in one packet; tiny sleep to collect fragments.
            self.sock.settimeout(0.15)
            try:
                while True:
                    rid, typ, payload = self._recv()
                    out.append(payload)
            except socket.timeout:
                break
            finally:
                self.sock.settimeout(15)
        return '\n'.join(p for p in out if p)
    def close(self):
        try: self.sock.close()
        except Exception: pass

if __name__ == '__main__':
    rc = Rcon()
    print(rc.command(' '.join(sys.argv[1:])))
    rc.close()
