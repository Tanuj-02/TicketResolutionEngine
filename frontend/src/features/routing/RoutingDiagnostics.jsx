import { PageTitle } from '../../components/UI';

export default function RoutingDiagnostics() {
  return (
    <>
      <PageTitle
        eyebrow="AUTOMATIC TICKET ROUTING"
        title="Routing diagnostics"
        description="Inspect automatic routing attempt outcomes, unassigned failure reasons, and retry eligibility."
      />
      <section className="panel p-6" aria-label="Routing diagnostics workspace">
        <p className="muted">
          Select a ticket to inspect its automatic routing attempts and diagnostic details.
        </p>
      </section>
    </>
  );
}
