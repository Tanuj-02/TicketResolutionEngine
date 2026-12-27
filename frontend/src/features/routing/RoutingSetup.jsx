import { useState } from 'react';
import { PageTitle } from '../../components/UI';
import CategorySkillForm from './CategorySkillForm';
import AgentSkillForm from './AgentSkillForm';
import AgentShiftCapacityForm from './AgentShiftCapacityForm';

export default function RoutingSetup() {
  const [selectedAgent, setSelectedAgent] = useState(null);

  return (
    <>
      <PageTitle
        eyebrow="AUTOMATIC TICKET ROUTING"
        title="Routing setup"
        description="Configure category skill requirements, agent skills, shift windows, and active-ticket capacities."
      />

      <div className="info-note mb-6" role="status">
        <strong>Backend dependency pending:</strong> The routing configuration HTTP endpoints
        owned by the routing service (proposed under <code>/api/routing</code> on port 8082) are
        not yet available in this branch. Forms grounded in confirmed contracts are shown below,
        and saving will be enabled once those endpoints are implemented.
      </div>

      <div className="flex flex-col gap-6">
        <CategorySkillForm />

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <AgentSkillForm
            selectedAgent={selectedAgent}
            onSelectAgent={setSelectedAgent}
          />

          <AgentShiftCapacityForm selectedAgent={selectedAgent} />
        </div>
      </div>
    </>
  );
}
