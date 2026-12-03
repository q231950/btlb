//
//  SignInView.swift
//
//
//  Created by Martin Kim Dung-Pham on 02.12.23.
//

import Combine
import CoreData
import Foundation
import SwiftUI

import AccessibilityIdentifiers
import Libraries
import LibraryCore
import LibraryUI
import Localization
import Persistence

struct SignInView: View {

    enum Field: Hashable {
        case username
        case password
    }

    @State private var username = ""
    @State private var password = ""
    @FocusState private var focusedField: Field?
    @ObservedObject private var viewModel: SignInViewModel
    @Environment(\.libraryProvider) private var libraryProvider: (any LibraryProvider)?
    @Environment(\.accountActivating) private var accountActivating: AccountActivating
    @FetchRequest private var libraries: FetchedResults<Persistence.Library>
    @Environment(\.dismiss) private var dismiss
    @Environment(\.dataStackProvider) private var dataStackProvider
    @ScaledMetric(relativeTo: .largeTitle) private var symbolSize: CGFloat = 60

    init(viewModel: SignInViewModel) {
        self.viewModel = viewModel

        _libraries = FetchRequest(sortDescriptors: [])
    }

    var body: some View {
        GeometryReader { geometry in
            ScrollView(.vertical) {
                VStack {
                    Image(systemName: "person.crop.circle.badge.plus")
                        .symbolRenderingMode(.palette)
                        .foregroundStyle(Color.init(white: 0.4), Color.secondary)
                        .font(.system(size: symbolSize))
                        .padding(.top, 60)
                        // Decoration, the title below says what this is.
                        .accessibilityHidden(true)


                    Text(Localization.CreateAccount.SignIn.title, bundle: .module)
                        .font(.title)
                        .bold()
                        .padding()

                    librarySelectionButton
                        .padding(.bottom)

                    VStack(alignment: .leading, spacing: 2) {
                        floatingLabel(Localization.CreateAccount.SignIn.usernamePlaceholder, isVisible: !username.isEmpty)

                        TextField(Localization.CreateAccount.SignIn.usernamePlaceholder, text: $username)
                            .textContentType(.username)
                            .focused($focusedField, equals: .username)
                            .accessibilityIdentifier(AccessibilityIdentifier.SignIn.username)
                    }
                    .padding(.bottom)

                    VStack(alignment: .leading, spacing: 2) {
                        floatingLabel(Localization.CreateAccount.SignIn.passwordPlaceholder, isVisible: !password.isEmpty)

                        SecureField(Localization.CreateAccount.SignIn.passwordPlaceholder, text: $password)
                            .textContentType(.password)
                            .focused($focusedField, equals: .password)
                            .accessibilityIdentifier(AccessibilityIdentifier.SignIn.password)
                    }

                    Spacer()
                        .frame(minHeight: 20, maxHeight: .infinity)

                    signInButton
                        .padding(.bottom)
                        .disabled(isSignInDisabled)
                        // Says what is missing while the button is dimmed.
                        .accessibilityHint(isSignInDisabled && !viewModel.isAuthenticating
                                           ? Text("account creation sign in button disabled accessibility hint", bundle: .module)
                                           : Text(verbatim: ""))
                }
                .padding()
                .frame(minHeight: geometry.size.height)
            }
            .frame(width: geometry.size.width)
        }
        .disabled(viewModel.isAuthenticating)
        .interactiveDismissDisabled(viewModel.isAuthenticating)
        .sheet(isPresented: $viewModel.isShowingLibrarySelection) {
            librarySelectionView
        }
        .sheet(isPresented: $viewModel.showSignInFailureAlert) {
            SignInFailureView(viewModel: SignInFailureView.ViewModel(library: LibraryModel(wrapping: viewModel.library)))
        }
        .sheet(isPresented: $viewModel.showsError) {
            SignInErrorView()
        }
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button(action: {
                    Task {
                        dismiss()
                    }
                }) {
                    Text("Cancel", bundle: .localization)
                }
            }
        }
    }

    private var isSignInDisabled: Bool {
        viewModel.isAuthenticating || viewModel.library == nil || username.isEmpty || password.isEmpty
    }

    /// The title of a field stays visible above it once there is text, a placeholder alone disappears when typing.
    /// VoiceOver already reads the field's title, so the label is hidden from it.
    @ViewBuilder private func floatingLabel(_ title: String, isVisible: Bool) -> some View {
        Text(title)
            .font(.footnote)
            .foregroundStyle(.secondary)
            .opacity(isVisible ? 1 : 0)
            .accessibilityHidden(true)
    }

    @ViewBuilder private var signInButton: some View {
        RoundedButton(loading: $viewModel.isAuthenticating, {
            viewModel.handleLogin(username: username,
                                  password: password,
                                  library: viewModel.library,
                                  libraryProvider: libraryProvider,
                                  accountActivator: accountActivating, dataStackProvider: dataStackProvider)
        }) {
            Text(Localization.CreateAccount.SignIn.signInButtonTitle)
        }
        .accessibilityIdentifier(AccessibilityIdentifier.SignIn.submit)
    }

    @ViewBuilder private var librarySelectionButton: some View {
        LibraryButton(name: viewModel.library?.name, subtitle: viewModel.library?.subtitle) {
            viewModel.isShowingLibrarySelection = true
        }
        // Here rather than in `LibraryButton`, which the account editor uses as well.
        .accessibilityIdentifier(AccessibilityIdentifier.SignIn.library)
    }

    @ViewBuilder private var librarySelectionView: some View {
        NavigationView {
            LibrarySelectionCoordinator(for: .login, persistentContainer: dataStackProvider.persistentContainer) { (library: Persistence.Library) in
                viewModel.library = library
                viewModel.isShowingLibrarySelection = false

                Task { @MainActor in
                    if username.isEmpty {
                        focusedField = .username
                    } else if password.isEmpty {
                        focusedField = .password
                    }
                }
            }
            .contentView
            .navigationTitle(Text("Libraries", bundle: .module))
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button(action: {
                        Task {
                            viewModel.isShowingLibrarySelection = false
                        }
                    }) {
                        Text("Cancel", bundle: .localization)
                    }
                }
            }
        }
    }
}

#Preview {
    NavigationStack {
        SignInView(viewModel: SignInViewModel(publisher: CurrentValueSubject<SignInState, Never>(.signedOut)))
    }
}

#Preview("Largest text") {
    NavigationStack {
        SignInView(viewModel: SignInViewModel(publisher: CurrentValueSubject<SignInState, Never>(.signedOut)))
    }
    .environment(\.dynamicTypeSize, .accessibility5)
}

