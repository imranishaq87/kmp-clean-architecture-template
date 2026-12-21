import SwiftUI
import UIKit
import ComposeApp

/// A genuinely native SwiftUI task list, backed by the shared Kotlin `TasksViewModel`.
struct NativeTasksView: View {
    @StateObject private var model = TasksObservable()
    @State private var newTitle = ""
    @FocusState private var isInputFocused: Bool

    var body: some View {
        NavigationView {
            List {
                Section {
                    HStack {
                        TextField("New task", text: $newTitle)
                            .focused($isInputFocused)
                            .accessibilityIdentifier("newTaskField")
                            .onSubmit(addTask)
                        Button("Add", action: addTask)
                            .accessibilityIdentifier("addTaskButton")
                    }
                }

                Section {
                    if model.isLoading && model.tasks.isEmpty {
                        ProgressView()
                    } else if let error = model.error {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(error).foregroundColor(.red)
                            Button("Retry", action: model.retry)
                        }
                    } else if model.tasks.isEmpty {
                        Text("No tasks yet").foregroundColor(.secondary)
                    }

                    ForEach(model.tasks, id: \.id) { task in
                        TaskRow(task: task) { model.toggle(task) }
                            .swipeActions {
                                Button(role: .destructive) {
                                    model.delete(task)
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                    }
                }
            }
            .dismissesKeyboardOnScroll()
            .navigationTitle("Tasks (SwiftUI)")
            // A Done button above the keyboard, so it can be put away without adding a task.
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") { isInputFocused = false }
                        .accessibilityIdentifier("keyboardDoneButton")
                }
            }
            // Messages are shown like the Compose snackbar: a short banner that goes away by
            // itself (or on tap), instead of a modal alert for every delete.
            .overlay(alignment: .bottom) {
                if let message = model.message {
                    MessageBanner(text: message.text) {
                        if model.message?.id == message.id { model.message = nil }
                    }
                    .id(message.id)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.easeInOut(duration: 0.25), value: model.message)
        }
        .navigationViewStyle(.stack)
    }

    private func addTask() {
        let submitted = newTitle
        // No checks here: the shared use case trims and validates, and a blank or too-long title
        // comes back as a message. Clear only after the task is really added, and only if the
        // user hasn't typed since, so a rejected title stays in the field for correction.
        model.add(submitted) {
            if newTitle == submitted { newTitle = "" }
        }
    }
}

private struct TaskRow: View {
    let task: ComposeApp.Task
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack {
                Image(systemName: task.isCompleted ? "checkmark.circle.fill" : "circle")
                    .foregroundColor(task.isCompleted ? .accentColor : .secondary)
                Text(task.title)
                    .strikethrough(task.isCompleted)
                    .foregroundColor(task.isCompleted ? .secondary : .primary)
            }
        }
        .buttonStyle(.plain)
    }
}

/// A short, non-modal message at the bottom of the screen. Dismisses itself after a few seconds
/// or when tapped, and is read out by VoiceOver.
private struct MessageBanner: View {
    let text: String
    let onDismiss: () -> Void

    var body: some View {
        Text(text)
            .font(.subheadline)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .shadow(color: .black.opacity(0.15), radius: 8, y: 2)
            .padding(.horizontal, 16)
            .padding(.bottom, 12)
            .onTapGesture(perform: onDismiss)
            .accessibilityAddTraits(.isButton)
            .accessibilityHint("Dismisses the message")
            .accessibilityIdentifier("messageBanner")
            .onAppear { UIAccessibility.post(notification: .announcement, argument: text) }
            .task {
                // `_Concurrency.` because the shared module also exports a type named `Task`.
                try? await _Concurrency.Task.sleep(nanoseconds: 3_000_000_000)
                onDismiss()
            }
    }
}

private extension View {
    /// Swiping the list hides the keyboard (iOS 16+). On iOS 15 the keyboard's Done button does it.
    @ViewBuilder
    func dismissesKeyboardOnScroll() -> some View {
        if #available(iOS 16.0, *) {
            scrollDismissesKeyboard(.immediately)
        } else {
            self
        }
    }
}
