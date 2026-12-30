import { useMemo, useState } from 'react';
import { useCategoriesQuery } from '../../app/api';
import { Alert } from '../../components/UI';
import EmptyState from '../../components/common/EmptyState';
import LoadingState from '../../components/common/LoadingState';
import RetryState from '../../components/common/RetryState';
import Icon from '../../components/Icon';

export default function CategorySkillForm({
  skills = [],
  mappings = [],
  isLoadingSkills = false,
  isLoadingMappings = false,
  routingError = null,
  onRetryRoutingData,
  onSaveMapping,
  isSaving = false,
}) {
  const isApiAvailable = typeof onSaveMapping === 'function';
  const {
    data: categories = [],
    isLoading: isLoadingCategories,
    isFetching: isFetchingCategories,
    error: categoriesError,
    refetch: refetchCategories,
  } = useCategoriesQuery();

  const [categoryId, setCategoryId] = useState('');
  const [skillId, setSkillId] = useState('');
  const [validationError, setValidationError] = useState('');
  const [saveError, setSaveError] = useState(null);
  const [successMessage, setSuccessMessage] = useState('');

  const mappingByCategoryId = useMemo(() => {
    const map = new Map();
    for (const mapping of mappings) {
      map.set(String(mapping.categoryId), String(mapping.skillId));
    }
    return map;
  }, [mappings]);

  const mappingDetailsByCategoryId = useMemo(() => {
    const map = new Map();
    for (const mapping of mappings) {
      map.set(String(mapping.categoryId), mapping);
    }
    return map;
  }, [mappings]);

  const skillById = useMemo(() => {
    const map = new Map();
    for (const skill of skills) {
      map.set(String(skill.id), skill);
    }
    return map;
  }, [skills]);

  function handleCategoryChange(event) {
    const nextCategoryId = event.target.value;
    setCategoryId(nextCategoryId);
    setSkillId(nextCategoryId ? (mappingByCategoryId.get(nextCategoryId) || '') : '');
    setValidationError('');
    setSaveError(null);
    setSuccessMessage('');
  }

  function handleSkillChange(event) {
    setSkillId(event.target.value);
    setValidationError('');
    setSaveError(null);
    setSuccessMessage('');
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (!isApiAvailable || isSaving) return;

    setValidationError('');
    setSaveError(null);
    setSuccessMessage('');

    if (!categoryId) {
      setValidationError('Please select a ticket category.');
      return;
    }
    if (!skillId) {
      setValidationError('Please select a required skill.');
      return;
    }

    try {
      await onSaveMapping({
        categoryId: Number(categoryId),
        skillId: Number(skillId),
      });
      const selectedCategory = categories.find(item => String(item.id) === categoryId);
      const selectedSkill = skillById.get(skillId);
      setSuccessMessage(
        `Mapped "${selectedCategory?.name || `Category #${categoryId}`}" to "${selectedSkill?.name || `Skill #${skillId}`}".`
      );
    } catch (error) {
      setSaveError(error);
    }
  }

  const isLoading = isLoadingCategories || isLoadingSkills || isLoadingMappings;

  return (
    <section className="panel p-6" aria-labelledby="routing-category-heading">
      <div className="panel-heading">
        <div>
          <span className="form-icon">
            <Icon name="book" />
          </span>
          <h2 id="routing-category-heading">Category-to-skill mapping</h2>
          <p>
            Map each ticket category to its required routing skill so incoming tickets can be
            matched to qualified agents.
          </p>
        </div>
        <span className="count-pill">{categories.length}</span>
      </div>

      {!isApiAvailable && (
        <div className="info-note mb-4" role="status">
          Existing categories load from <code>GET /api/categories</code>. Saving mappings and
          listing routing skills require Ankit&apos;s routing configuration APIs (not yet
          implemented in <code>routing-service</code>).
        </div>
      )}

      {categoriesError && (
        <RetryState
          error={categoriesError}
          onRetry={refetchCategories}
          isRetrying={isFetchingCategories}
          title="Unable to load categories"
          compact
        />
      )}

      {routingError && (
        <div className="mt-3">
          <RetryState
            error={routingError}
            onRetry={onRetryRoutingData}
            title="Unable to load routing skills"
            compact
          />
        </div>
      )}

      {isLoading ? (
        <div className="mt-4">
          <LoadingState message="Loading categories and skill mappings…" compact />
        </div>
      ) : !categoriesError && !categories.length ? (
        <div className="mt-4">
          <EmptyState
            title="No ticket categories available."
            description="Create a category in Administration before configuring category-to-skill mappings."
            iconName="book"
          />
        </div>
      ) : (
        <>
          <form className="admin-form mt-4" onSubmit={handleSubmit} noValidate>
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label htmlFor="routing-category-select">Ticket category</label>
                <select
                  id="routing-category-select"
                  value={categoryId}
                  onChange={handleCategoryChange}
                  disabled={isSaving || !categories.length}
                >
                  <option value="">Choose a category</option>
                  {categories.map(category => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="routing-skill-select">Required skill</label>
                <select
                  id="routing-skill-select"
                  value={skillId}
                  onChange={handleSkillChange}
                  disabled={!isApiAvailable || isSaving || !skills.length}
                >
                  <option value="">
                    {!isApiAvailable
                      ? 'Skills API not yet available'
                      : skills.length
                        ? 'Choose a skill'
                        : 'No skills available'}
                  </option>
                  {skills.map(skill => (
                    <option key={skill.id} value={skill.id}>
                      {skill.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {validationError && <Alert>{validationError}</Alert>}
            <Alert error={saveError} />
            <Alert success>{successMessage}</Alert>

            <button
              type="submit"
              className="button button-primary mt-4"
              disabled={!isApiAvailable || isSaving || !skills.length}
            >
              {isSaving
                ? 'Saving mapping…'
                : categoryId && mappingByCategoryId.has(categoryId)
                  ? 'Update mapping'
                  : 'Save mapping'}
            </button>
          </form>

          <div className="mt-6">
            <h3>Existing categories &amp; mappings</h3>
            <div className="category-grid mt-3">
              {categories.map(category => {
                const mapping = mappingDetailsByCategoryId.get(String(category.id));
                const mappedSkillId = mappingByCategoryId.get(String(category.id));
                const mappedSkill = mappedSkillId ? skillById.get(mappedSkillId) : null;
                const mappedSkillName = mappedSkill?.name || mapping?.skillName;
                return (
                  <article key={category.id}>
                    <Icon name="book" size={20} />
                    <div>
                      <h3>{category.name}</h3>
                      <p>
                        {!isApiAvailable
                          ? 'Skill mapping pending routing API'
                          : mappedSkillName
                            ? `Required skill: ${mappedSkillName}${mapping?.skillActive === false ? ' (inactive)' : ''}`
                            : 'Unmapped'}
                      </p>
                      <small>Category #{category.id}</small>
                    </div>
                  </article>
                );
              })}
            </div>
          </div>
        </>
      )}
    </section>
  );
}
