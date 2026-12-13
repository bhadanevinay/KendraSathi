import { test } from 'node:test';
import { MemoryStore } from './memory.js';
import { scenarios } from './scenarios.js';
test('business workflows, concurrent submissions, isolation, validation, idempotency, outbox, CSV and API guards',async()=>scenarios(new MemoryStore()));
