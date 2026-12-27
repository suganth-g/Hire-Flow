import React, { useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft, ArrowRight, CheckCircle2, AlertTriangle, Plus, Trash2, Save, Rocket, Eye, ArrowUp, ArrowDown, Link2,
} from 'lucide-react';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Badge } from '@/components/common/Badge';
import { Button } from '@/components/common/Button';
import { Modal } from '@/components/common/Modal';
import { useToast } from '@/components/common/Toast';
import { workflowOpsApi, type WorkflowConnectionDto, type WorkflowNodeDto, type WorkflowNodeType } from '@/services/hireflowApi';

const NODE_TYPES: WorkflowNodeType[] = [
  'START',
  'APPLICATION_RECEIVED',
  'RESUME_REVIEW',
  'ELIGIBILITY_CHECK',
  'RECRUITER_SCREENING',
  'CODING_ASSESSMENT',
  'TECHNICAL_INTERVIEW',
  'HR_INTERVIEW',
  'HIRING_MANAGER_REVIEW',
  'APPROVAL',
  'OFFER_PREPARATION',
  'MANUAL_DECISION',
  'NOTIFICATION',
  'END',
];

const ROLE_OPTIONS = ['ORG_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER'];

interface EditableGraphState {
  workflowId: number;
  name: string;
  description: string;
  nodes: WorkflowNodeDto[];
  connections: WorkflowConnectionDto[];
}

export const WorkflowBuilderPage: React.FC = () => {
  const { id } = useParams<{ id?: string }>();
  const navigate = useNavigate();
  const { toast } = useToast();
  const queryClient = useQueryClient();

  const { data: workflows = [] } = useQuery({
    queryKey: ['phase18-workflows-for-builder'],
    queryFn: () => workflowOpsApi.listWorkflows('ALL'),
  });

  const targetId = id ? Number(id) : workflows[0]?.id;

  const { data: detail, isLoading } = useQuery({
    queryKey: ['phase18-workflow-detail', targetId],
    queryFn: () => workflowOpsApi.getWorkflow(targetId as number),
    enabled: Boolean(targetId),
  });

  // Maintain user-edited overlay only when modified, derived cleanly from loaded query data
  const [edited, setEdited] = useState<EditableGraphState | null>(null);
  const [selectedKey, setSelectedKey] = useState<string>('start');
  const [changeNotes, setChangeNotes] = useState('Updated stages and transition graph');
  const [previewOpen, setPreviewOpen] = useState(false);

  const [newConnSource, setNewConnSource] = useState('');
  const [newConnTarget, setNewConnTarget] = useState('');
  const [newConnLabel, setNewConnLabel] = useState('Next Stage');

  const activeGraph: EditableGraphState | null = useMemo(() => {
    if (edited && detail && edited.workflowId === detail.summary.id) {
      return edited;
    }
    if (!detail?.activeDraftOrVersion) return null;
    return {
      workflowId: detail.summary.id,
      name: detail.summary.name,
      description: detail.summary.description || '',
      nodes: detail.activeDraftOrVersion.nodes,
      connections: detail.activeDraftOrVersion.connections,
    };
  }, [detail, edited]);

  const mutateGraph = (updater: (cur: EditableGraphState) => EditableGraphState) => {
    if (!activeGraph) return;
    setEdited(updater(activeGraph));
  };

  const selectedNode = useMemo(
    () => activeGraph?.nodes.find((n) => n.nodeKey === selectedKey) || activeGraph?.nodes[0] || null,
    [activeGraph, selectedKey]
  );

  const saveDraftMutation = useMutation({
    mutationFn: () => {
      if (!activeGraph) throw new Error('No workflow selected');
      return workflowOpsApi.saveDraft(activeGraph.workflowId, {
        name: activeGraph.name,
        description: activeGraph.description,
        changeNotes,
        nodes: activeGraph.nodes.map((n, idx) => ({
          ...n,
          stageOrder: idx + 1,
          positionX: 60 + idx * 180,
          positionY: 120,
        })),
        connections: activeGraph.connections.map((c, idx) => ({
          sourceNodeKey: c.sourceNodeKey,
          targetNodeKey: c.targetNodeKey,
          conditionLabel: c.conditionLabel,
          priorityOrder: idx + 1,
        })),
      });
    },
    onSuccess: (updated) => {
      toast({ title: `Draft v${updated.summary.activeVersion} saved`, type: 'success' });
      setEdited(null);
      queryClient.invalidateQueries({ queryKey: ['phase18-workflow-detail', targetId] });
      queryClient.invalidateQueries({ queryKey: ['phase18-workflows'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Save failed';
      toast({ title: msg, type: 'error' });
    },
  });

  const validateMutation = useMutation({
    mutationFn: () => {
      if (!activeGraph) throw new Error('No workflow loaded');
      return workflowOpsApi.validatePreview({
        nodes: activeGraph.nodes as unknown as Array<Record<string, unknown>>,
        connections: activeGraph.connections as unknown as Array<Record<string, unknown>>,
      });
    },
  });

  const publishMutation = useMutation({
    mutationFn: async () => {
      if (!activeGraph) throw new Error('No workflow loaded');
      if (edited) {
        await workflowOpsApi.saveDraft(activeGraph.workflowId, {
          name: activeGraph.name,
          description: activeGraph.description,
          changeNotes,
          nodes: activeGraph.nodes as unknown as Array<Record<string, unknown>>,
          connections: activeGraph.connections as unknown as Array<Record<string, unknown>>,
        });
      }
      return workflowOpsApi.publishWorkflow(activeGraph.workflowId, { changeNotes, activate: true });
    },
    onSuccess: (pub) => {
      toast({ title: `Published v${pub.summary.publishedVersion} and activated workflow`, type: 'success' });
      setEdited(null);
      queryClient.invalidateQueries({ queryKey: ['phase18-workflow-detail', targetId] });
      queryClient.invalidateQueries({ queryKey: ['phase18-workflows'] });
    },
    onError: (err: unknown) => {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Validation failed on publish';
      toast({ title: msg, type: 'error' });
    },
  });

  const addStage = (nodeType: WorkflowNodeType) => {
    mutateGraph((cur) => {
      const key = `${nodeType.toLowerCase()}_${cur.nodes.length + 1}`;
      const nextNodes: WorkflowNodeDto[] = [
        ...cur.nodes,
        {
          nodeKey: key,
          nodeType,
          label: nodeType.replace(/_/g, ' '),
          description: '',
          stageOrder: cur.nodes.length + 1,
          positionX: 60 + cur.nodes.length * 180,
          positionY: 120,
          allowedRoles: ['ORG_ADMIN', 'RECRUITER', 'HIRING_MANAGER'],
          slaHours: 48,
          timeoutHours: 72,
          maxRetries: 2,
          requiresHumanDecision: nodeType === 'APPROVAL' || nodeType === 'MANUAL_DECISION',
        },
      ];
      setSelectedKey(key);
      return { ...cur, nodes: nextNodes };
    });
  };

  const removeStage = (nodeKey: string) => {
    mutateGraph((cur) => ({
      ...cur,
      nodes: cur.nodes.filter((n) => n.nodeKey !== nodeKey),
      connections: cur.connections.filter((c) => c.sourceNodeKey !== nodeKey && c.targetNodeKey !== nodeKey),
    }));
  };

  const moveStage = (index: number, delta: -1 | 1) => {
    mutateGraph((cur) => {
      const target = index + delta;
      if (target < 0 || target >= cur.nodes.length) return cur;
      const arr = [...cur.nodes];
      const [item] = arr.splice(index, 1);
      arr.splice(target, 0, item);
      return { ...cur, nodes: arr };
    });
  };

  const updateSelectedNode = (patch: Partial<WorkflowNodeDto>) => {
    if (!selectedNode) return;
    mutateGraph((cur) => ({
      ...cur,
      nodes: cur.nodes.map((n) => (n.nodeKey === selectedNode.nodeKey ? { ...n, ...patch } : n)),
    }));
  };

  const addConnection = () => {
    if (!newConnSource || !newConnTarget || newConnSource === newConnTarget) return;
    mutateGraph((cur) => {
      if (cur.connections.some((c) => c.sourceNodeKey === newConnSource && c.targetNodeKey === newConnTarget)) {
        return cur;
      }
      return {
        ...cur,
        connections: [
          ...cur.connections,
          {
            sourceNodeKey: newConnSource,
            targetNodeKey: newConnTarget,
            conditionLabel: newConnLabel || 'Transition',
            priorityOrder: cur.connections.length + 1,
          },
        ],
      };
    });
  };

  if (isLoading || !activeGraph || !detail) {
    return (
      <div className="space-y-4">
        <div className="h-10 w-64 rounded-xl bg-slate-200 animate-pulse" />
        <div className="h-72 rounded-2xl border border-slate-200 bg-white animate-pulse" />
      </div>
    );
  }

  const liveValidation = validateMutation.data ?? detail.validation;

  return (
    <div className="space-y-6">
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Button variant="outline" size="sm" onClick={() => navigate('/workflows')}>
            <ArrowLeft className="h-4 w-4" /> All Workflows
          </Button>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-xl font-bold text-slate-900">{activeGraph.name}</h1>
              <Badge variant={detail.summary.status === 'ACTIVE' ? 'success' : 'primary'}>
                {detail.summary.status} • v{detail.summary.activeVersion}
              </Badge>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              Immutable versioning: editing a published workflow automatically creates the next draft snapshot.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          <Button size="sm" variant="outline" onClick={() => setPreviewOpen(true)}>
            <Eye className="h-3.5 w-3.5" /> Preview
          </Button>
          <Button size="sm" variant="outline" onClick={() => validateMutation.mutate()}>
            Validate Graph
          </Button>
          <Button size="sm" variant="secondary" onClick={() => saveDraftMutation.mutate()} disabled={saveDraftMutation.isPending}>
            <Save className="h-3.5 w-3.5" /> Save Draft
          </Button>
          <Button size="sm" onClick={() => publishMutation.mutate()} disabled={publishMutation.isPending}>
            <Rocket className="h-3.5 w-3.5" /> Publish Version
          </Button>
        </div>
      </div>

      {/* Validation Status Banner */}
      <div
        className={`rounded-2xl border p-4 flex items-start gap-3 ${
          liveValidation.valid ? 'border-emerald-200 bg-emerald-50/70' : 'border-amber-200 bg-amber-50'
        }`}
      >
        {liveValidation.valid ? (
          <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0 mt-0.5" />
        ) : (
          <AlertTriangle className="h-5 w-5 text-amber-600 shrink-0 mt-0.5" />
        )}
        <div className="text-xs space-y-1">
          <p className="font-semibold text-slate-900">
            {liveValidation.valid
              ? `Valid DAG topology (${activeGraph.nodes.length} nodes, ${activeGraph.connections.length} connections)`
              : 'Graph validation errors must be resolved before publishing'}
          </p>
          {liveValidation.errors.map((err) => (
            <p key={err} className="text-red-700">• {err}</p>
          ))}
          {liveValidation.warnings.map((w) => (
            <p key={w} className="text-amber-700">• {w}</p>
          ))}
        </div>
      </div>

      {/* Visual Node Flow Canvas */}
      <Card>
        <CardHeader>
          <span className="text-sm font-semibold text-slate-900">Visual Stage Flow Canvas</span>
          <div className="flex flex-wrap gap-1.5">
            {(['RESUME_REVIEW', 'CODING_ASSESSMENT', 'TECHNICAL_INTERVIEW', 'APPROVAL', 'MANUAL_DECISION', 'NOTIFICATION'] as WorkflowNodeType[]).map((nt) => (
              <Button key={nt} size="sm" variant="outline" onClick={() => addStage(nt)}>
                <Plus className="h-3 w-3" /> {nt.replace(/_/g, ' ')}
              </Button>
            ))}
          </div>
        </CardHeader>
        <CardContent className="bg-slate-50/70 overflow-x-auto">
          <div className="flex items-center gap-2 min-w-max py-4 px-2">
            {activeGraph.nodes.map((node, idx) => {
              const isSelected = selectedNode?.nodeKey === node.nodeKey;
              const outCount = activeGraph.connections.filter((c) => c.sourceNodeKey === node.nodeKey).length;
              return (
                <React.Fragment key={node.nodeKey}>
                  <div
                    onClick={() => setSelectedKey(node.nodeKey)}
                    className={`w-52 rounded-2xl border p-3.5 bg-white shadow-xs transition-all cursor-pointer ${
                      isSelected ? 'border-blue-600 ring-2 ring-blue-500/20' : 'border-slate-200 hover:border-blue-300'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-1 mb-1.5">
                      <Badge variant={node.requiresHumanDecision ? 'warning' : node.nodeType === 'START' || node.nodeType === 'END' ? 'primary' : 'outline'}>
                        {node.nodeType}
                      </Badge>
                      <span className="text-[11px] font-mono text-slate-400">#{idx + 1}</span>
                    </div>
                    <p className="text-sm font-semibold text-slate-900 truncate">{node.label}</p>
                    <p className="text-[11px] text-slate-500 mt-1">
                      SLA {node.slaHours}h • {outCount} transition(s)
                    </p>
                    <div className="flex items-center justify-between mt-2.5 pt-2 border-t border-slate-100">
                      <div className="flex gap-1">
                        <button
                          onClick={(e) => { e.stopPropagation(); moveStage(idx, -1); }}
                          className="p-1 rounded hover:bg-slate-100 text-slate-500 cursor-pointer"
                          title="Move earlier"
                        >
                          <ArrowUp className="h-3 w-3" />
                        </button>
                        <button
                          onClick={(e) => { e.stopPropagation(); moveStage(idx, 1); }}
                          className="p-1 rounded hover:bg-slate-100 text-slate-500 cursor-pointer"
                          title="Move later"
                        >
                          <ArrowDown className="h-3 w-3" />
                        </button>
                      </div>
                      {node.nodeType !== 'START' && node.nodeType !== 'END' && (
                        <button
                          onClick={(e) => { e.stopPropagation(); removeStage(node.nodeKey); }}
                          className="p-1 rounded hover:bg-red-50 text-red-500 cursor-pointer"
                          title="Remove stage"
                        >
                          <Trash2 className="h-3 w-3" />
                        </button>
                      )}
                    </div>
                  </div>
                  {idx < activeGraph.nodes.length - 1 && (
                    <ArrowRight className="h-4 w-4 text-slate-400 shrink-0" />
                  )}
                </React.Fragment>
              );
            })}
          </div>
        </CardContent>
      </Card>

      {/* Inspector + Connection Editor */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold text-slate-900">
              Stage Configuration: {selectedNode?.label || 'None'}
            </h2>
            {selectedNode && <Badge variant="outline">{selectedNode.nodeKey}</Badge>}
          </CardHeader>
          <CardContent className="space-y-4">
            {selectedNode ? (
              <>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Stage Label</label>
                    <input
                      value={selectedNode.label}
                      onChange={(e) => updateSelectedNode({ label: e.target.value })}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Node Type</label>
                    <select
                      value={selectedNode.nodeType}
                      onChange={(e) => updateSelectedNode({
                        nodeType: e.target.value,
                        requiresHumanDecision: e.target.value === 'APPROVAL' || e.target.value === 'MANUAL_DECISION',
                      })}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                    >
                      {NODE_TYPES.map((nt) => <option key={nt} value={nt}>{nt}</option>)}
                    </select>
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">Stage Description</label>
                  <textarea
                    value={selectedNode.description || ''}
                    onChange={(e) => updateSelectedNode({ description: e.target.value })}
                    rows={2}
                    className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                  />
                </div>

                <div className="grid grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">SLA Hours</label>
                    <input
                      type="number"
                      min={1}
                      value={selectedNode.slaHours}
                      onChange={(e) => updateSelectedNode({ slaHours: Number(e.target.value) || 24 })}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Timeout Hours</label>
                    <input
                      type="number"
                      min={1}
                      value={selectedNode.timeoutHours}
                      onChange={(e) => updateSelectedNode({ timeoutHours: Number(e.target.value) || 72 })}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Max Retries</label>
                    <input
                      type="number"
                      min={0}
                      max={10}
                      value={selectedNode.maxRetries}
                      onChange={(e) => updateSelectedNode({ maxRetries: Number(e.target.value) || 0 })}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
                    />
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1.5">Allowed Stage Roles</label>
                  <div className="flex flex-wrap gap-2">
                    {ROLE_OPTIONS.map((role) => {
                      const active = selectedNode.allowedRoles.includes(role);
                      return (
                        <button
                          key={role}
                          type="button"
                          onClick={() => {
                            const next = active
                              ? selectedNode.allowedRoles.filter((r) => r !== role)
                              : [...selectedNode.allowedRoles, role];
                            updateSelectedNode({ allowedRoles: next.length ? next : ['ORG_ADMIN'] });
                          }}
                          className={`px-2.5 py-1 rounded-lg text-xs font-medium border cursor-pointer ${
                            active ? 'bg-blue-50 border-blue-300 text-blue-700' : 'bg-white border-slate-200 text-slate-600'
                          }`}
                        >
                          {role}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </>
            ) : (
              <p className="text-xs text-slate-500">Select a stage node in the canvas above.</p>
            )}
          </CardContent>
        </Card>

        {/* Connections & Draft Metadata */}
        <Card>
          <CardHeader>
            <div className="flex items-center gap-2">
              <Link2 className="h-4 w-4 text-blue-600" />
              <h2 className="text-sm font-semibold text-slate-900">Stage Connections & Version Notes</h2>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
              <select
                value={newConnSource}
                onChange={(e) => setNewConnSource(e.target.value)}
                className="rounded-xl border border-slate-200 px-2.5 py-2 text-xs text-slate-900"
              >
                <option value="">Source node...</option>
                {activeGraph.nodes.map((n) => (
                  <option key={n.nodeKey} value={n.nodeKey}>{n.label} ({n.nodeKey})</option>
                ))}
              </select>
              <select
                value={newConnTarget}
                onChange={(e) => setNewConnTarget(e.target.value)}
                className="rounded-xl border border-slate-200 px-2.5 py-2 text-xs text-slate-900"
              >
                <option value="">Target node...</option>
                {activeGraph.nodes.map((n) => (
                  <option key={n.nodeKey} value={n.nodeKey}>{n.label} ({n.nodeKey})</option>
                ))}
              </select>
              <div className="flex gap-1.5">
                <input
                  value={newConnLabel}
                  onChange={(e) => setNewConnLabel(e.target.value)}
                  placeholder="Label"
                  className="w-full rounded-xl border border-slate-200 px-2.5 py-2 text-xs text-slate-900"
                />
                <Button size="sm" onClick={addConnection}>Add</Button>
              </div>
            </div>

            <div className="max-h-48 overflow-y-auto divide-y divide-slate-100 border border-slate-200 rounded-xl">
              {activeGraph.connections.map((c) => (
                <div key={`${c.sourceNodeKey}->${c.targetNodeKey}`} className="px-3 py-2 flex items-center justify-between text-xs">
                  <span className="font-mono text-slate-700">
                    {c.sourceNodeKey} → {c.targetNodeKey}
                    {c.conditionLabel && <span className="text-slate-400 font-sans ml-2">({c.conditionLabel})</span>}
                  </span>
                  <button
                    onClick={() => mutateGraph((cur) => ({
                      ...cur,
                      connections: cur.connections.filter(
                        (x) => !(x.sourceNodeKey === c.sourceNodeKey && x.targetNodeKey === c.targetNodeKey)
                      ),
                    }))}
                    className="text-red-500 hover:text-red-700 cursor-pointer"
                  >
                    Remove
                  </button>
                </div>
              ))}
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Draft / Version Change Notes</label>
              <input
                value={changeNotes}
                onChange={(e) => setChangeNotes(e.target.value)}
                className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-900"
              />
            </div>

            <div className="pt-2 border-t border-slate-100">
              <p className="text-xs font-semibold text-slate-700 mb-2">Version History ({detail.versions.length})</p>
              <div className="space-y-1.5 max-h-28 overflow-y-auto">
                {detail.versions.map((v) => (
                  <div key={v.id} className="flex items-center justify-between text-xs bg-slate-50 px-3 py-1.5 rounded-lg">
                    <span>v{v.versionNumber} — {v.changeNotes || v.status}</span>
                    <Badge variant={v.status === 'PUBLISHED' ? 'success' : v.status === 'DRAFT' ? 'primary' : 'default'}>{v.status}</Badge>
                  </div>
                ))}
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* Workflow Preview Modal */}
      <Modal
        open={previewOpen}
        onClose={() => setPreviewOpen(false)}
        title={`Workflow Preview: ${activeGraph.name}`}
        description="Read-only execution sequence prior to activation."
        maxWidth="xl"
      >
        <div className="space-y-3">
          {activeGraph.nodes.map((n, i) => (
            <div key={n.nodeKey} className="flex items-start gap-3 rounded-xl border border-slate-200 p-3 bg-slate-50/50">
              <span className="h-6 w-6 rounded-full bg-blue-600 text-white text-xs font-bold flex items-center justify-center shrink-0">
                {i + 1}
              </span>
              <div className="flex-1">
                <div className="flex items-center justify-between">
                  <p className="text-sm font-semibold text-slate-900">{n.label}</p>
                  <Badge variant={n.requiresHumanDecision ? 'warning' : 'outline'}>{n.nodeType}</Badge>
                </div>
                <p className="text-xs text-slate-500 mt-0.5">{n.description || 'Standard workflow stage'}</p>
                <p className="text-[11px] text-slate-400 mt-1">
                  Allowed Roles: {n.allowedRoles.join(', ')} • SLA: {n.slaHours}h • Timeout: {n.timeoutHours}h
                </p>
              </div>
            </div>
          ))}
        </div>
      </Modal>
    </div>
  );
};
