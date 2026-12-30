import { useState } from 'react';
import {
  useCategorySkillMappingsQuery,
  useRoutingSkillsQuery,
  useSaveCategorySkillMutation,
} from '../../app/api';
import { PageTitle } from '../../components/UI';
import CategorySkillForm from './CategorySkillForm';
import AgentSkillForm from './AgentSkillForm';
import AgentShiftCapacityForm from './AgentShiftCapacityForm';

export default function RoutingSetup() {
  const [selectedAgent, setSelectedAgent] = useState(null);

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

  const [saveCategorySkill, { isLoading: isSavingMapping }] = useSaveCategorySkillMutation();

  function handleRetryCategoryRoutingData() {
    if (skillsError) refetchSkills();
    if (mappingsError) refetchMappings();
  }

  async function handleSaveCategoryMapping({ categoryId, skillId }) {
    return saveCategorySkill({ categoryId, skillId }).unwrap();
  }

  return (
    <>
      <PageTitle
        eyebrow="AUTOMATIC TICKET ROUTING"
        title="Routing setup"
        description="Configure category skill requirements, agent skills, shift windows, and active-ticket capacities."
      />

      <div className="info-note mb-6" role="status">
        <strong>Partial backend wiring:</strong> Category skill mappings are connected to{' '}
        <code>/api/routing</code> on port 8082. Agent skills, shifts, and capacity forms remain
        staged for the next steps.
      </div>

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
          />

          <AgentShiftCapacityForm selectedAgent={selectedAgent} />
        </div>
      </div>
    </>
  );
}
