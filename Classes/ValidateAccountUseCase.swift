//
//  ValidateAccountUseCase.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 04.10.24.
//  Copyright © 2024 neoneon. All rights reserved.
//

import Foundation
import os

import Paper
import LibraryCore

/// Validates an account's credentials
public struct ValidateAccountUseCase: AccountValidatingUseCase {

    private let log = OSLog(subsystem: "com.elbedev.sync", category: "\(ValidateAccountUseCase.self)")

    public init() {}

    public func validate(account: String?, password: String?, library: LibraryModel) async throws -> LibraryCore.ValidationStatus {
        #if DEBUG
        // the UI tests' failure, error and slow sign-ins, which reach no library
        if let signInStub = UITestHooks.signInStub {
            os_log("Validating with the UI test sign-in stub", log: self.log, type: .debug)
            return try await signInStub.validate(account: account, password: password, library: library)
        }
        #endif

        // the demo account signs in at any library without reaching it
        if LibraryCore.DemoAccount.matches(username: account, password: password) {
            os_log("Signing in to the demo account", log: self.log, type: .debug)
            return .valid
        }

        guard let wrappedLibrary = Paper.LibraryList().libraryForIdentifier(identifier: library.id) else {
            throw NSError.unknownLibraryError()
        }
        let configuration = Paper.Configuration(username: account, password: password, apiConfiguration: wrappedLibrary.api)

        let authenticator = Authenticator(configuration: configuration)
        os_log("Verifying credentials", log: self.log, type: .debug)
        let status = try await authenticator.verifyCredentials()

        return status.asValidationStatus
    }
}
