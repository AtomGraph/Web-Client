/*
 * YASQE as a plain editor over a form's textarea.
 *
 * YASQE 4 dropped fromTextArea() and grew features of a standalone query page: it keeps the query in
 * localStorage, runs it against its own endpoint (a query button, Ctrl/Cmd-Enter), builds share links and
 * reads the URL fragment back into the editor, and looks terms up on LOV. The page hosting the editor does
 * all of that itself, so they are off here, once, for every editor on the page; what stays is the editing:
 * syntax highlighting and checking, folding, and completion of prefixes (the bundled prefix.cc list, no
 * network) and of the query's own variables.
 */
(function (Yasqe) {
    var defaults = Yasqe.defaults;

    defaults.persistenceId = null;
    defaults.showQueryButton = false;
    defaults.createShareableLink = null;
    defaults.createShortLink = null;
    defaults.consumeShareLink = null;
    defaults.resizeable = false;
    defaults.editorHeight = ""; // no inline height: the page's stylesheet sizes the editor
    defaults.prefixCcApi = null;
    defaults.autocompleters = ["prefixes", "variables"];
    delete defaults.extraKeys["Ctrl-Enter"];
    delete defaults.extraKeys["Cmd-Enter"];
    delete defaults.extraKeys["Ctrl-S"];
    Yasqe.Autocompleters.prefixes.persistenceId = null; // its own storage id, separate from the editor's

    // the editor goes right after the textarea, which it hides; the textarea takes the editor's value when its
    // form submits, as CodeMirror.fromTextArea() did, so until then it still holds the value the page rendered
    Yasqe.fromTextArea = function (textarea, config) {
        var yasqe = new Yasqe(textarea.parentNode, Object.assign({ value: textarea.value }, config));
        textarea.parentNode.insertBefore(yasqe.rootEl, textarea.nextSibling);
        textarea.style.display = "none";
        if (textarea.form) textarea.form.addEventListener("submit", function () { textarea.value = yasqe.getValue(); });
        yasqe.refresh();
        return yasqe;
    };
})(Yasqe);
