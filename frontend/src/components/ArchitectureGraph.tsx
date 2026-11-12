import { memo, useEffect, useMemo, useState } from 'react';
import {
  Background,
  ControlButton,
  Controls,
  Handle,
  MarkerType,
  Position,
  ReactFlow,
  useReactFlow,
  useStore,
  type Edge,
  type Node,
  type NodeProps,
} from '@xyflow/react';
import { Box, Maximize, Minus, Plus, Search } from 'lucide-react';
import type { ArchitectureComponent, ArchitectureResult, Dependency } from '../types/api';
import { graphLayout } from '../utils/graph';

export type Selection =
  | { kind: 'component'; component: ArchitectureComponent }
  | { kind: 'dependency'; dependency: Dependency; index: number };
type ComponentNode = Node<{ component: ArchitectureComponent; muted: boolean }, 'component'>;

const ArchitectureNode = memo(function ArchitectureNode({
  data,
  selected,
}: NodeProps<ComponentNode>) {
  return (
    <div
      className={`architecture-node ${selected ? 'selected' : ''} ${data.component.basis === 'HYPOTHESIS' ? 'hypothesis-node' : ''}`}
      style={{ opacity: data.muted ? 0.3 : 1 }}
    >
      <Handle type="target" position={Position.Left} isConnectable={false} />
      <div className="node-heading">
        <span className="node-icon">
          <Box size={17} />
        </span>
        <span className="node-kind">
          {data.component.kind === 'JAVA_TYPE' ? 'JAVA-КОМПОНЕНТ' : data.component.kind}
        </span>
        <span className={`node-dot ${data.component.basis === 'HYPOTHESIS' ? 'amber' : ''}`} />
      </div>
      <strong title={data.component.name}>{data.component.name}</strong>
      <span className="node-id" title={data.component.id}>
        {data.component.id}
      </span>
      <Handle type="source" position={Position.Right} isConnectable={false} />
    </div>
  );
});
const nodeTypes = { component: ArchitectureNode };

function FitGraphOnResize() {
  const { fitView } = useReactFlow();
  const width = useStore((state) => state.width);
  const height = useStore((state) => state.height);
  useEffect(() => {
    if (!width || !height) return;
    const frame = requestAnimationFrame(() => void fitView({ padding: 0.25, maxZoom: 1 }));
    return () => cancelAnimationFrame(frame);
  }, [width, height, fitView]);
  return null;
}

function GraphControls() {
  const { zoomIn, zoomOut, fitView } = useReactFlow();
  return (
    <Controls
      showZoom={false}
      showFitView={false}
      showInteractive={false}
      aria-label="Масштаб графа"
    >
      <ControlButton aria-label="Увеличить граф" title="Увеличить" onClick={() => void zoomIn()}>
        <Plus size={15} />
      </ControlButton>
      <ControlButton aria-label="Уменьшить граф" title="Уменьшить" onClick={() => void zoomOut()}>
        <Minus size={15} />
      </ControlButton>
      <ControlButton
        aria-label="Показать весь граф"
        title="Показать весь граф"
        onClick={() => void fitView({ padding: 0.25, maxZoom: 1 })}
      >
        <Maximize size={14} />
      </ControlButton>
    </Controls>
  );
}

export function ArchitectureGraph({
  result,
  selection,
  onSelect,
}: {
  result: ArchitectureResult;
  selection: Selection | null;
  onSelect: (value: Selection | null) => void;
}) {
  const [search, setSearch] = useState('');
  const positions = useMemo(() => graphLayout(result), [result]);
  const nodes: ComponentNode[] = useMemo(
    () =>
      result.components.map((component) => ({
        id: component.id,
        type: 'component',
        position: positions.get(component.id) || { x: 0, y: 0 },
        data: {
          component,
          muted:
            !!search &&
            !`${component.name} ${component.id}`.toLowerCase().includes(search.toLowerCase()),
        },
        selected: selection?.kind === 'component' && selection.component.id === component.id,
      })),
    [result, positions, search, selection],
  );
  const edges: Edge[] = useMemo(
    () =>
      result.dependencies.map((dependency, index) => ({
        id: `edge-${index}`,
        source: dependency.sourceId,
        target: dependency.targetId,
        label: dependency.type,
        type: 'smoothstep',
        selected: selection?.kind === 'dependency' && selection.index === index,
        markerEnd: {
          type: MarkerType.ArrowClosed,
          color: dependency.basis === 'HYPOTHESIS' ? '#ad8536' : '#66978a',
        },
        style: {
          stroke: dependency.basis === 'HYPOTHESIS' ? '#ad8536' : '#66978a',
          strokeWidth: 1.5,
          ...(dependency.basis === 'HYPOTHESIS' ? { strokeDasharray: '5 4' } : {}),
        },
        labelStyle: { fill: '#64746f', fontSize: 10, fontWeight: 600 },
        labelBgStyle: { fill: '#f6f9f7' },
        labelBgPadding: [7, 4] as [number, number],
        labelBgBorderRadius: 4,
      })),
    [result, selection],
  );
  return (
    <div className="graph-container">
      <div className="graph-toolbar">
        <div>
          <span className="live-dot" />
          <strong>Карта архитектуры</strong>
          <span className="muted">
            {result.components.length} компонентов · {result.dependencies.length} связей
          </span>
        </div>
        <div className="search-input compact">
          <Search size={15} />
          <input
            aria-label="Найти компонент на графе"
            placeholder="Найти компонент"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
      </div>
      <div className="graph-canvas" role="region" aria-label="Интерактивный граф архитектуры">
        <ReactFlow<ComponentNode>
          nodes={nodes}
          edges={edges}
          nodeTypes={nodeTypes}
          fitView
          fitViewOptions={{ padding: 0.25, maxZoom: 1 }}
          minZoom={0.15}
          maxZoom={1.6}
          nodesDraggable={false}
          nodesConnectable={false}
          deleteKeyCode={null}
          onNodeClick={(_, node) => onSelect({ kind: 'component', component: node.data.component })}
          onEdgeClick={(_, edge) => {
            const index = Number(edge.id.slice(5));
            onSelect({ kind: 'dependency', dependency: result.dependencies[index], index });
          }}
          onPaneClick={() => onSelect(null)}
        >
          <Background color="#cfd9d2" gap={22} size={1} />
          <GraphControls />
          <FitGraphOnResize />
        </ReactFlow>
      </div>
      <div className="graph-legend">
        <span>
          <i className="legend-dot" />
          Факт из исходников
        </span>
        <span>
          <i className="legend-dot hypothesis" />
          Архитектурная гипотеза
        </span>
        <span className="legend-tip">Выберите компонент или связь, чтобы открыть основания</span>
      </div>
    </div>
  );
}
