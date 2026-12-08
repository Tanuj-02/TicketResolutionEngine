import { useState } from 'react';
import { UserAvatar } from '../../components/UserAvatar';
import { formatRoleLabel } from '../../utils/roleUtils';
import { ReplyForm } from './ReplyForm';
import { MAX_COMMENT_LENGTH } from './commentService';

const ROLE_BADGE_CLASSES = {
  ADMIN: 'bg-amber-50 text-amber-700 border-amber-200',
  AGENT: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  USER: 'bg-slate-100 text-slate-700 border-slate-200',
};

function formatTimestamp(isoString) {
  if (!isoString) return { relative: '', full: '' };
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return { relative: isoString, full: isoString };

  const diffSeconds = Math.floor((Date.now() - date.getTime()) / 1000);
  let relative;
  if (diffSeconds < 60) {
    relative = 'Just now';
  } else if (diffSeconds < 3600) {
    const mins = Math.floor(diffSeconds / 60);
    relative = `${mins} ${mins === 1 ? 'minute' : 'minutes'} ago`;
  } else if (diffSeconds < 86400) {
    const hours = Math.floor(diffSeconds / 3600);
    relative = `${hours} ${hours === 1 ? 'hour' : 'hours'} ago`;
  } else {
    const days = Math.floor(diffSeconds / 86400);
    relative = `${days} ${days === 1 ? 'day' : 'days'} ago`;
  }

  const full = date.toLocaleString();
  return { relative, full };
}

export function CommentItem({
  comment,
  currentUser,
  onReply,
  onEdit,
  onDelete,
  depth = 0,
}) {
  const [showReplyBox, setShowReplyBox] = useState(false);
  const [isEditing, setIsEditing] = useState(false);
  const [editText, setEditText] = useState(comment.content);
  const [editError, setEditError] = useState(null);
  const [isSavingEdit, setIsSavingEdit] = useState(false);

  const [confirmingDelete, setConfirmingDelete] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [actionError, setActionError] = useState(null);

  const { relative, full } = formatTimestamp(comment.createdAt);
  const badgeStyle = ROLE_BADGE_CLASSES[comment.authorRole] || ROLE_BADGE_CLASSES.USER;

  async function handleSaveEdit(e) {
    e.preventDefault();
    if (isSavingEdit) return;

    const trimmed = editText.trim();
    if (!trimmed) {
      setEditError('Comment cannot be empty.');
      return;
    }
    if (trimmed.length > MAX_COMMENT_LENGTH) {
      setEditError(`Comment cannot exceed ${MAX_COMMENT_LENGTH} characters.`);
      return;
    }

    setEditError(null);
    setIsSavingEdit(true);
    try {
      await onEdit(comment.id, trimmed);
      setIsEditing(false);
    } catch (err) {
      setEditError(err?.details?.content || err?.message || 'Failed to update comment.');
    } finally {
      setIsSavingEdit(false);
    }
  }

  async function handleConfirmDelete() {
    if (isDeleting) return;
    setActionError(null);
    setIsDeleting(true);
    try {
      await onDelete(comment.id);
      setConfirmingDelete(false);
    } catch (err) {
      setActionError(err?.message || 'Failed to delete comment.');
    } finally {
      setIsDeleting(false);
    }
  }

  async function handleReplySubmit(content) {
    await onReply(comment.id, content);
    setShowReplyBox(false);
  }

  const hasReplies = Array.isArray(comment.replies) && comment.replies.length > 0;

  return (
    <div className="space-y-3">
      <div className="flex items-start gap-3">
        <UserAvatar
          username={comment.authorUsername}
          role={comment.authorRole}
          size={depth > 0 ? 'sm' : 'md'}
          deleted={comment.deleted}
        />

        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <span
              className={`text-sm font-semibold ${
                comment.deleted ? 'text-slate-400 italic' : 'text-slate-900'
              }`}
            >
              {comment.deleted ? 'Deleted User' : comment.authorUsername}
            </span>

            {!comment.deleted && comment.authorRole && (
              <span
                className={`inline-flex items-center rounded-full border px-2 py-0.5 text-[11px] font-medium ${badgeStyle}`}
              >
                {formatRoleLabel(comment.authorRole)}
              </span>
            )}

            <span className="text-xs text-slate-500" title={full}>
              {relative}
            </span>

            {!comment.deleted && comment.edited && (
              <span
                className="text-[11px] italic text-slate-400"
                title={comment.updatedAt ? `Edited ${new Date(comment.updatedAt).toLocaleString()}` : 'Edited'}
              >
                (edited)
              </span>
            )}
          </div>

          {isEditing ? (
            <form onSubmit={handleSaveEdit} className="mt-2 space-y-2">
              <textarea
                rows={3}
                value={editText}
                onChange={(e) => {
                  setEditText(e.target.value);
                  if (editError) setEditError(null);
                }}
                disabled={isSavingEdit}
                className="w-full resize-y rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
              />
              {editError && (
                <p role="alert" className="text-xs font-medium text-red-600">
                  {editError}
                </p>
              )}
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs text-slate-500">
                  {editText.length}/{MAX_COMMENT_LENGTH}
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setIsEditing(false);
                      setEditText(comment.content);
                      setEditError(null);
                    }}
                    disabled={isSavingEdit}
                    className="rounded-md px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 cursor-pointer"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={isSavingEdit || !editText.trim()}
                    className="rounded-md bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
                  >
                    {isSavingEdit ? 'Saving...' : 'Save'}
                  </button>
                </div>
              </div>
            </form>
          ) : (
            <p
              className={`mt-1 whitespace-pre-wrap break-words text-sm leading-relaxed ${
                comment.deleted ? 'italic text-slate-400' : 'text-slate-700'
              }`}
            >
              {comment.content}
            </p>
          )}

          {actionError && (
            <p role="alert" className="mt-1 text-xs font-medium text-red-600">
              {actionError}
            </p>
          )}

          {!comment.deleted && !isEditing && (
            <div className="mt-2 flex flex-wrap items-center gap-3 text-xs font-medium">
              {comment.canReply && (
                <button
                  type="button"
                  onClick={() => setShowReplyBox((prev) => !prev)}
                  className="text-slate-500 hover:text-indigo-600 cursor-pointer"
                >
                  {showReplyBox ? 'Cancel Reply' : 'Reply'}
                </button>
              )}

              {comment.canEdit && (
                <button
                  type="button"
                  onClick={() => {
                    setEditText(comment.content);
                    setEditError(null);
                    setIsEditing(true);
                    setConfirmingDelete(false);
                  }}
                  className="text-slate-500 hover:text-indigo-600 cursor-pointer"
                >
                  Edit
                </button>
              )}

              {comment.canDelete && !confirmingDelete && (
                <button
                  type="button"
                  onClick={() => setConfirmingDelete(true)}
                  className="text-slate-500 hover:text-red-600 cursor-pointer"
                >
                  Delete
                </button>
              )}

              {confirmingDelete && (
                <span className="inline-flex items-center gap-2 rounded-md bg-red-50 px-2 py-0.5 text-red-700">
                  <span>Delete comment?</span>
                  <button
                    type="button"
                    onClick={handleConfirmDelete}
                    disabled={isDeleting}
                    className="font-semibold text-red-700 hover:underline disabled:opacity-50 cursor-pointer"
                  >
                    {isDeleting ? 'Deleting...' : 'Confirm'}
                  </button>
                  <button
                    type="button"
                    onClick={() => setConfirmingDelete(false)}
                    disabled={isDeleting}
                    className="text-slate-600 hover:underline cursor-pointer"
                  >
                    Cancel
                  </button>
                </span>
              )}
            </div>
          )}

          {showReplyBox && (
            <ReplyForm
              currentUser={currentUser}
              parentAuthor={comment.authorUsername}
              onSubmit={handleReplySubmit}
              onCancel={() => setShowReplyBox(false)}
            />
          )}
        </div>
      </div>

      {hasReplies && (
        <div className="ml-5 sm:ml-9 border-l-2 border-slate-200 pl-3 sm:pl-5 space-y-4">
          {comment.replies.map((reply) => (
            <CommentItem
              key={reply.id}
              comment={reply}
              currentUser={currentUser}
              onReply={onReply}
              onEdit={onEdit}
              onDelete={onDelete}
              depth={depth + 1}
            />
          ))}
        </div>
      )}
    </div>
  );
}
