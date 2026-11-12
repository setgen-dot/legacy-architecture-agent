import { describe, expect, it } from 'vitest';
import type { ArchitectureResult } from '../types/api';
import { graphLayout } from './graph';

const result: ArchitectureResult = {
  summary: '',
  limitations: [],
  components: ['a', 'b', 'c'].map((id) => ({
    id,
    name: id,
    description: '',
    kind: 'CLASS',
    basis: 'FACT',
    evidence: [],
  })),
  dependencies: [],
};
describe('architecture layout', () => {
  it('lays out cyclic dependencies without losing nodes or producing invalid coordinates', () => {
    const cycle = {
      ...result,
      dependencies: [
        ['a', 'b'],
        ['b', 'c'],
        ['c', 'a'],
      ].map(([sourceId, targetId]) => ({
        sourceId,
        targetId,
        type: 'IMPORT',
        basis: 'FACT' as const,
        evidence: [],
      })),
    };
    const positions = graphLayout(cycle);
    expect(positions.size).toBe(3);
    for (const position of positions.values())
      expect(Number.isFinite(position.x) && Number.isFinite(position.y)).toBe(true);
    expect(new Set([...positions.values()].map((point) => `${point.x}:${point.y}`)).size).toBe(3);
  });
  it('does not invent components for an unresolved dependency', () => {
    const positions = graphLayout({
      ...result,
      dependencies: [
        { sourceId: 'a', targetId: 'unknown', type: 'CALL', basis: 'HYPOTHESIS', evidence: [] },
      ],
    });
    expect([...positions.keys()]).toEqual(['a', 'b', 'c']);
  });
});
