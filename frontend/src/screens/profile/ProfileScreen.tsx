import { useState } from 'react';
import {
  Alert,
  Image,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Banner, Button, Screen, TextField } from '../../components';
import { useAuth } from '../../context/AuthContext';
import { colors, spacing } from '../../theme';
import { validateEmail, validateRequired } from '../../utils/validation';

/**
 * User account information and profile management screen.
 * Displays profile details with an in-place editing mode for updating full name and email.
 */
export function ProfileScreen() {
  const { user, updateUser } = useAuth();

  const companyName =
    user?.companyName ??
    (user?.businessId ? `Business #${user.businessId}` : 'Assigned Business');

  const [isEditing, setIsEditing] = useState(false);
  const [fullName, setFullName] = useState(user?.fullName ?? 'Example User');
  const [email, setEmail] = useState(user?.email ?? 'user@example.com');
  const [errors, setErrors] = useState<{ fullName?: string; email?: string }>(
    {},
  );
  const [savedSuccess, setSavedSuccess] = useState(false);

  const handleStartEdit = () => {
    setFullName(user?.fullName ?? '');
    setEmail(user?.email ?? '');
    setErrors({});
    setSavedSuccess(false);
    setIsEditing(true);
  };

  const handleCancelEdit = () => {
    setIsEditing(false);
    setErrors({});
  };

  const handleSaveEdit = () => {
    const nameErr = validateRequired(fullName, 'Name');
    const emailErr = validateEmail(email);

    if (nameErr || emailErr) {
      setErrors({ fullName: nameErr, email: emailErr });
      return;
    }

    updateUser({
      fullName: fullName.trim(),
      email: email.trim(),
    });

    setIsEditing(false);
    setSavedSuccess(true);
  };

  const handleAvatarPress = () => {
    Alert.alert(
      'Profile Picture',
      'Avatar change flow: needs client confirmation.',
    );
  };

  return (
    <Screen title="Profile">
      <View style={styles.photoContainer}>
        <Pressable
          accessibilityRole="button"
          accessibilityLabel="Change profile picture"
          onPress={handleAvatarPress}
          style={styles.avatarCircle}
        >
          {user?.avatarUrl ? (
            <Image
              source={{ uri: user.avatarUrl }}
              style={styles.avatarImage}
            />
          ) : (
            <Text style={styles.avatarInitial}>
              {user?.fullName?.charAt(0) ?? 'U'}
            </Text>
          )}
          <View style={styles.photoBadge}>
            <Text style={styles.photoBadgeText}>Photo</Text>
          </View>
        </Pressable>
      </View>

      {savedSuccess && (
        <Banner
          message="User account information updated successfully."
          variant="success"
        />
      )}

      {!isEditing ? (
        <View style={styles.detailsList}>
          <View style={styles.detailSection}>
            <Text style={styles.label}>Name</Text>
            <Text style={styles.value}>
              {user?.fullName ?? 'Example User'}
            </Text>
          </View>
          <View style={styles.divider} />

          <View style={styles.detailSection}>
            <Text style={styles.label}>Email</Text>
            <Text style={styles.value}>
              {user?.email ?? 'user@example.com'}
            </Text>
          </View>
          <View style={styles.divider} />

          <View style={styles.detailSection}>
            <Text style={styles.label}>Company</Text>
            <Text style={styles.value}>{companyName}</Text>
          </View>
          <View style={styles.divider} />

          <View style={styles.detailSection}>
            <Text style={styles.label}>Role</Text>
            <Text style={styles.value}>
              {user?.role
                ? user.role.replace('_', ' ')
                : 'Manager'}
            </Text>
          </View>
          <View style={styles.divider} />

          <View style={styles.actionContainer}>
            <Button
              title="Edit profile"
              variant="outline"
              onPress={handleStartEdit}
            />
          </View>

          <Text style={styles.avatarNote}>
            Avatar change flow: needs client confirmation.
          </Text>
        </View>
      ) : (
        <View style={styles.editForm}>
          <TextField
            label="Name"
            value={fullName}
            onChangeText={setFullName}
            error={errors.fullName}
            autoCapitalize="words"
          />

          <TextField
            label="Email"
            value={email}
            onChangeText={setEmail}
            error={errors.email}
            keyboardType="email-address"
            autoCapitalize="none"
          />

          {/* Company affiliation is scoped to the business tenant and managed at the organization level */}
          <View style={styles.detailSection}>
            <Text style={styles.label}>Company</Text>
            <Text style={styles.readOnlyRole}>
              {companyName} (Organization)
            </Text>
          </View>

          <View style={styles.detailSection}>
            <Text style={styles.label}>Role</Text>
            <Text style={styles.readOnlyRole}>
              {user?.role ?? 'Manager'} (Managed by administrator)
            </Text>
          </View>

          <View style={styles.editActions}>
            <Button title="Save changes" onPress={handleSaveEdit} />
            <Button
              title="Cancel"
              variant="outline"
              onPress={handleCancelEdit}
            />
          </View>
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  photoContainer: {
    alignItems: 'center',
    marginTop: spacing.sm,
    marginBottom: spacing.xl,
  },
  avatarCircle: {
    width: 88,
    height: 88,
    borderRadius: 44,
    backgroundColor: colors.primaryLight,
    borderWidth: 2,
    borderColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
  },
  avatarImage: {
    width: 84,
    height: 84,
    borderRadius: 42,
  },
  avatarInitial: {
    fontSize: 32,
    fontWeight: '700',
    color: colors.primary,
  },
  photoBadge: {
    position: 'absolute',
    bottom: -6,
    backgroundColor: colors.white,
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: colors.border,
  },
  photoBadgeText: {
    fontSize: 10,
    fontWeight: '600',
    color: colors.muted,
  },
  detailsList: {
    marginTop: spacing.sm,
  },
  detailSection: {
    paddingVertical: spacing.md,
  },
  label: {
    fontSize: 12,
    fontWeight: '500',
    color: colors.muted,
    marginBottom: 4,
  },
  value: {
    fontSize: 16,
    fontWeight: '500',
    color: colors.text,
  },
  divider: {
    height: 1,
    backgroundColor: colors.border,
  },
  actionContainer: {
    marginTop: spacing.xl,
  },
  avatarNote: {
    fontSize: 12,
    color: colors.muted,
    textAlign: 'center',
    marginTop: spacing.md,
  },
  editForm: {
    marginTop: spacing.sm,
  },
  readOnlyRole: {
    fontSize: 14,
    color: colors.muted,
    marginTop: 2,
  },
  editActions: {
    marginTop: spacing.lg,
    gap: spacing.sm,
  },
});
