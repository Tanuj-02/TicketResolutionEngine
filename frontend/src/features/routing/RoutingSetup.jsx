import { useState } from 'react';
import {
  useAgentRoutingConfigurationQuery,
  useCategorySkillMappingsQuery,
  useRoutingSkillsQuery,
  useSaveAgentCapacityMutation,
  useSaveAgentShiftsMutation,
  useSaveAgentSkillsMutation,
  useSaveCategorySkillMutation,
} from '../../app/api';
import { PageTitle } from '../../components/UI';
import CategorySkillForm from './CategorySkillForm';
import AgentSkillForm from './AgentSkillForm';
import AgentShiftCapacityForm from './AgentShiftCapacityForm';

export default function RoutingSetup() {
  const [selectedAgent, setSelectedAgent] = useState(null);
  const selectedAgentId = selectedAgent?.id;

  const {
    data: skills = [],
    isLoading: isLoadingSkills,
    error: skillsError,
    refetch: refetchSkills,
  } = useRoutingSkillsQuery(true);

  const {
    data: categoryMappings = [],
    isLoading: isLoadingMappings,
    error: mappingsError,
    refetch: refetchMappings,
  } = useCategorySkillMappingsQuery();

  const {
    currentData: agentConfig,
    isLoading: isLoadingAgentConfig,
    isFetching: isFetchingAgentConfig,
    error: agentConfigError,
    refetch: refetchAgentConfig,
  } = useAgentRoutingConfigurationQuery(selectedAgentId, {
    skip: !selectedAgentId,
  });

  const [saveCategorySkill, { isLoading: isSavingMapping }] = useSaveCategorySkillMutation();
  const [saveAgentSkills, { isLoading: isSavingAgentSkills }] = useSaveAgentSkillsMutation();
  const [saveAgentShifts, { isLoading: isSavingAgentShifts }] = useSaveAgentShiftsMutation();
  const [saveAgentCapacity, { isLoading: isSavingAgentCapacity }] = useSaveAgentCapacityMutation();

  function handleRetryCategoryRoutingData() {
    if (skillsError) refetchSkills();
    if (mappingsError) refetchMappings();
  }

  function handleRetryAgentConfig() {
    if (skillsError) refetchSkills();
    if (agentConfigError) refetchAgentConfig();
  }

  async function handleSaveCategoryMapping({ categoryId, skillId }) {
    return saveCategorySkill({ categoryId, skillId }).unwrap();
  }

  async function handleSaveAgentSkills({ agentId, skillIds }) {
    return saveAgentSkills({ agentId, skillIds }).unwrap();
  }

  async function handleSaveAgentShifts({ agentId, shifts }) {
    return saveAgentShifts({ agentId, shifts }).unwrap();
  }

  async function handleSaveAgentCapacity({ agentId, maxActive }) {
    return saveAgentCapacity({ agentId, maxActive }).unwrap();
  }

  const isAgentConfigPending = Boolean(selectedAgentId)
    && (isLoadingAgentConfig || (isFetchingAgentConfig && !agentConfig));

  return (
    <>
      <PageTitle
        eyebrow="AUTOMATIC TICKET ROUTING"
        title="Routing setup"
        description="Configure category skill requirements, agent skills, shift windows, and active-ticket capacities."
      />

      <div className="flex flex-col gap-6">
        <CategorySkillForm
          skills={skills}
          mappings={categoryMappings}
          isLoadingSkills={isLoadingSkills}
          isLoadingMappings={isLoadingMappings}
          routingError={skillsError || mappingsError}
          onRetryRoutingData={handleRetryCategoryRoutingData}
          onSaveMapping={handleSaveCategoryMapping}
          isSaving={isSavingMapping}
        />

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <AgentSkillForm
            selectedAgent={selectedAgent}
            onSelectAgent={setSelectedAgent}
            skills={skills}
            initialSkillIds={agentConfig?.skillIds || []}
            isLoadingConfig={isLoadingSkills || isAgentConfigPending}
            configError={agentConfigError || (selectedAgentId ? skillsError : null)}
            onRetryConfig={handleRetryAgentConfig}
            onSaveSkills={handleSaveAgentSkills}
            isSaving={isSavingAgentSkills}
          />

          <AgentShiftCapacityForm
            selectedAgent={selectedAgent}
            initialShifts={agentConfig?.shifts || []}
            initialMaxActive={agentConfig?.maxActive ?? null}
            isLoadingConfig={isAgentConfigPending}
            configError={agentConfigError}
            onRetryConfig={refetchAgentConfig}
            onSaveShifts={handleSaveAgentShifts}
            isSavingShifts={isSavingAgentShifts}
            onSaveCapacity={handleSaveAgentCapacity}
            isSavingCapacity={isSavingAgentCapacity}
          />
        </div>
      </div>
    </>
  );
}
