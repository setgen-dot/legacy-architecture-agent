import dagre from '@dagrejs/dagre';
import type { ArchitectureResult } from '../types/api';

export function graphLayout(result: ArchitectureResult) {
  const graph = new dagre.graphlib.Graph({ multigraph: true });
  graph.setDefaultEdgeLabel(() => ({}));
  graph.setGraph({ rankdir: 'LR', ranksep: 95, nodesep: 42, marginx: 28, marginy: 28 });
  const ids = new Set(result.components.map((component) => component.id));
  for (const component of result.components)
    graph.setNode(component.id, { width: 236, height: 104 });
  result.dependencies.forEach((edge, index) => {
    if (ids.has(edge.sourceId) && ids.has(edge.targetId))
      graph.setEdge(edge.sourceId, edge.targetId, {}, String(index));
  });
  dagre.layout(graph);
  return new Map(
    result.components.map((component) => {
      const node = graph.node(component.id);
      return [component.id, { x: node.x - 118, y: node.y - 52 }];
    }),
  );
}
