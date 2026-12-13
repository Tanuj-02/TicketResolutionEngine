import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useCategoriesQuery, useSolvedTicketsQuery } from '../app/api';
import { PageTitle, Alert, Loading, Empty, Badge } from '../components/UI';
import Icon from '../components/Icon';
export default function Knowledge() {
  const [categoryId, setCategoryId] = useState('');
  const [page, setPage] = useState(0);
  const {
    data: categories = [],
    error: categoryError
  } = useCategoriesQuery();
  const {
    data,
    isFetching,
    error
  } = useSolvedTicketsQuery({
    categoryId: Number(categoryId),
    page
  }, {
    skip: !categoryId
  });
  return <>
    <PageTitle eyebrow="DON’T START FROM SCRATCH" title="The solved library" description="Good solutions deserve to be found again. Explore them by category." />
    <div className="panel knowledge-filter">
      <span className="form-icon">
        <Icon name="book" />
      </span>
      <div>
        <label htmlFor="libraryCategory">Choose a category</label>
        <select id="libraryCategory" value={categoryId} onChange={event => {
          setCategoryId(event.target.value);
          setPage(0);
        }}>
          <option value="">Select a category to explore</option>
          {categories.map(category => <option key={category.id} value={category.id}>
            {category.name}
          </option>)}
        </select>
      </div>
      <p className="muted text-sm">Resolved and closed tickets <br />with a recorded solution.</p>
    </div>
    <Alert error={categoryError || error} />
    {!categoryId ? <Empty title="A little knowledge, ready when you are." text="Choose a category above to see what worked before." /> : isFetching ? <Loading text="Opening the library…" /> : !data?.content?.length ? <Empty title="No solutions here just yet." text="Resolved tickets with saved resolutions will appear here." /> : <>
      <div className="solutions-grid">
        {data.content.map(ticket => <article className="panel solution-card" key={ticket.id}>
          <div className="flex items-center justify-between gap-3">
            <small className="eyebrow">
              {ticket.categoryName}
            </small>
            <Badge value={ticket.status} />
          </div>
          <h2>
            <Link to={`/tickets/${ticket.id}`}>
              {ticket.title}
            </Link>
          </h2>
          <p className="muted">
            {ticket.description}
          </p>
          <div className="solution-answer">
            <span><Icon name="check" size={16} />WHAT WORKED</span>
            <p>
              {ticket.resolution}
            </p>
          </div>
          <Link className="text-link" to={`/tickets/${ticket.id}`}>Open ticket <Icon name="arrow" size={16} /></Link>
        </article>)}
      </div>
      <div className="pagination justify-end mt-6">
        <button className="button button-secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
        <span>Page {page + 1} of {data.totalPages}</span>
        <button className="button button-secondary" disabled={data.last} onClick={() => setPage(page + 1)}>Next</button>
      </div>
    </>}
  </>;
}
