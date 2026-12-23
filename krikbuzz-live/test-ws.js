// 50-client WebSocket fan-out & ordering check (Node.js 20+)
// Usage: node test-ws.js [wsUrl] [clientCount] [durationMs]
// Example: node test-ws.js "ws://localhost:8080/ws?matchId=demo&since=0" 50 30000

const url = process.argv[2] || "ws://localhost:8080/ws?matchId=demo&since=0";
const N = Number(process.argv[3] || 50);
const durationMs = Number(process.argv[4] || 30000);

const seen = Array.from({ length: N }, () => []);
const errors = Array(N).fill(0);

console.log(`Connecting ${N} WebSocket clients to ${url} for ${durationMs}ms...`);

for (let i = 0; i < N; i++) {
  const ws = new WebSocket(url);
  ws.onmessage = (e) => {
    try {
      const m = JSON.parse(e.data);
      if (m.type === "ball") {
        seen[i].push(m.seq);
      }
    } catch {
      errors[i]++;
    }
  };
  ws.onerror = () => {
    errors[i]++;
  };
}

setTimeout(() => {
  let ok = 0;
  seen.forEach((seqs, i) => {
    const strictlyIncreasing = seqs.every((v, k) => k === 0 || v > seqs[k - 1]);
    if (seqs.length > 0 && strictlyIncreasing && errors[i] === 0) {
      ok++;
    }
    console.log(
      `client=${i} balls=${seqs.length} increasing=${strictlyIncreasing} errors=${errors[i]}`
    );
  });
  console.log(`\nSummary: ${ok}/${N} clients passed.`);
  process.exit(ok === N ? 0 : 1);
}, durationMs);
