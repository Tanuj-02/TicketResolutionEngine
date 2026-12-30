import { useState } from 'react';
import { Alert } from '../../components/UI';
import UserSelect from '../../components/UserSelect';
import LoadingState from '../../components/common/LoadingState';
import RetryState from '../../components/common/RetryState';
import { displayName } from '../../components/format';
import Icon from '../../components/Icon';

function normalizeSkillIds(skillIds = []) {
  return [...new Set(skillIds.map(Number).filter(id => Number.isInteger(id) && id > 0))];
}

function AgentSkillEditor({
  selectedAgent,
  skills,
  initialSkillIds,
  initialSignature,
  isApiAvailable,
  onSaveSkills,
  isSaving,
}) {
  const [selectedSkillIds, setSelectedSkillIds] = useState(() => normalizeSkillIds(initialSkillIds));
  const [syncedSignature, setSyncedSignature] = useState(initialSignature);
  const [saveError, setSaveError] = useState(null);
  const [successMessage, setSuccessMessage] = useState('');

  if (initialSignature !== syncedSignature) {
    setSyncedSignature(initialSignature);
    setSelectedSkillIds(normalizeSkillIds(initialSkillIds));
  }

  function toggleSkill(skillId) {
    const numericId = Number(skillId);
    setSelectedSkillIds(prev => (
      prev.includes(numericId)
        ? prev.filter(id => id !== numericId)
        : [...prev, numericId]
    ));
    setSaveError(null);
    setSuccessMessage('');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (!isApiAvailable || isSaving) return;

    setSaveError(null);
    setSuccessMessage('');

    const uniqueSkillIds = normalizeSkillIds(selectedSkillIds);
    try {
      await onSaveSkills({
        agentId: selectedAgent.id,
        skillIds: uniqueSkillIds,
      });
      setSuccessMessage(`Updated skills for ${displayName(selectedAgent.username)}.`);
    } catch (error) {
      setSaveError(error);
    }
  }

  return (
    <form className="admin-form mt-4" onSubmit={handleSubmit} noValidate>
      <p className="field-hint mb-3">
        Configuring skills for <strong>{displayName(selectedAgent.username)}</strong> ({selectedAgent.email}, Agent #{selectedAgent.id}).
      </p>

      {!skills.length ? (
        <p className="muted">
          {isApiAvailable
            ? 'No routing skills are available yet.'
            : 'Available skills will appear here once Ankit’s routing skills API is implemented.'}
        </p>
      ) : (
        <fieldset className="border border-(--line) rounded-lg p-4">
          <legend className="px-1 text-sm font-semibold">Assigned skills</legend>
          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
            {skills.map(skill => {
              const numericId = Number(skill.id);
              const checked = selectedSkillIds.includes(numericId);
              return (
                <label
                  key={numericId}
                  className="flex items-center gap-2 rounded-md border border-(--line) px-3 py-2 cursor-pointer"
                >
                  <input
                    type="checkbox"
                    checked={checked}
                    disabled={!isApiAvailable || isSaving}
                    onChange={() => toggleSkill(numericId)}
                  />
                  <span>{skill.name}</span>
                </label>
              );
            })}
          </div>
        </fieldset>
      )}

      <Alert error={saveError} />
      <Alert success>{successMessage}</Alert>

      <button
        type="submit"
        className="button button-primary mt-4"
        disabled={!isApiAvailable || isSaving || !skills.length}
      >
        {isSaving ? 'Saving skills…' : 'Save agent skills'}
      </button>
    </form>
  );
}

export default function AgentSkillForm({
  selectedAgent = null,
  onSelectAgent,
  skills = [],
  initialSkillIds = [],
  isLoadingConfig = false,
  configError = null,
  onRetryConfig,
  onSaveSkills,
  isSaving = false,
}) {
  const isApiAvailable = typeof onSaveSkills === 'function';
  const normalizedInitial = normalizeSkillIds(initialSkillIds);
  const initialSignature = [...normalizedInitial].sort((a, b) => a - b).join(',');
  const editorKey = String(selectedAgent?.id || 'none');

  return (
    <section className="panel p-6" aria-labelledby="routing-agent-skills-heading">
      <div className="panel-heading">
        <div>
          <span className="form-icon">
            <Icon name="user" />
          </span>
          <h2 id="routing-agent-skills-heading">Agent skill assignment</h2>
          <p>
            Search enabled support agents and manage the skills associated with each responder.
          </p>
        </div>
      </div>

      {!isApiAvailable && (
        <div className="info-note mb-4" role="status">
          Agent search reuses <code>GET /api/admin/users?role=AGENT&amp;enabled=true</code>.
          Reading and saving assigned skills require Ankit&apos;s agent configuration API (not yet
          implemented in <code>routing-service</code>).
        </div>
      )}

      <div className="admin-form">
        <p className="field-label">Search and select an agent</p>
        <UserSelect
          agentsOnly
          value={selectedAgent}
          onChange={onSelectAgent}
        />
      </div>

      {!selectedAgent ? (
        <p className="field-hint mt-4">Select an enabled agent above to view or update skills.</p>
      ) : configError ? (
        <div className="mt-4">
          <RetryState
            error={configError}
            onRetry={onRetryConfig}
            title="Unable to load agent skills"
            compact
          />
        </div>
      ) : isLoadingConfig ? (
        <div className="mt-4">
          <LoadingState message="Loading agent skills…" compact />
        </div>
      ) : (
        <AgentSkillEditor
          key={editorKey}
          selectedAgent={selectedAgent}
          skills={skills}
          initialSkillIds={normalizedInitial}
          initialSignature={initialSignature}
          isApiAvailable={isApiAvailable}
          onSaveSkills={onSaveSkills}
          isSaving={isSaving}
        />
      )}
    </section>
  );
}
