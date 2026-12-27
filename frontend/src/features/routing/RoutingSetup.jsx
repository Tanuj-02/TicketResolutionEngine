import { PageTitle } from '../../components/UI';
import Icon from '../../components/Icon';
import CategorySkillForm from './CategorySkillForm';

export default function RoutingSetup() {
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
          <section className="panel p-6" aria-labelledby="routing-agent-skills-heading">
            <span className="form-icon">
              <Icon name="user" />
            </span>
            <h2 id="routing-agent-skills-heading">Agent skill assignment</h2>
            <p className="muted mt-2">
              Search enabled support agents and manage the skills associated with each responder.
            </p>
          </section>

          <section className="panel p-6" aria-labelledby="routing-shift-capacity-heading">
            <span className="form-icon">
              <Icon name="clock" />
            </span>
            <h2 id="routing-shift-capacity-heading">Shifts &amp; capacity</h2>
            <p className="muted mt-2">
              Define UTC shift windows and the maximum number of active tickets an agent can hold.
            </p>
          </section>
        </div>
      </div>
    </>
  );
}
